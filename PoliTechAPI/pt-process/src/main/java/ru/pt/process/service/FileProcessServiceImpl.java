package ru.pt.process.service;


import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.pt.api.dto.errors.ErrorConstants;
import ru.pt.api.dto.errors.ErrorModel;
import ru.pt.api.dto.exception.NotFoundException;
import ru.pt.api.dto.exception.UnprocessableEntityException;
import ru.pt.api.dto.product.PvPackage;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.policy.StdPolicy;
import ru.pt.api.dto.product.PvFile;
import ru.pt.api.service.file.FileService;
import ru.pt.files.service.InsuredListPdfBuilder;
import ru.pt.files.service.InsuredListPdfBuilder2;
import ru.pt.api.service.process.FileProcessService;
import ru.pt.db.repository.PolicyIndexRepository;
import ru.pt.db.repository.PolicyRepository;
import ru.pt.domain.model.VariableContext;
import ru.pt.domain.model.VariableContextImpl;
import ru.pt.product.repository.ProductRepository;
import ru.pt.product.repository.ProductVersionRepository;
import ru.pt.api.service.product.ProductService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class FileProcessServiceImpl implements FileProcessService {

    private final Logger logger = LoggerFactory.getLogger(FileProcessServiceImpl.class);
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final PolicyIndexRepository policyIndexRepository;
    private final ProductRepository productRepository;
    private final PolicyRepository policyRepository;
    private final ProductVersionRepository productVersionRepository;
    private final FileService fileService;
    private final InsuredListPdfBuilder insuredListPdfBuilder;
    private final InsuredListPdfBuilder2 insuredListPdfBuilder2;
    private final PreProcessService preProcessService;
    private final PostProcessService postProcessService;

    private final ProductService productService;

    public FileProcessServiceImpl(
            PolicyIndexRepository policyIndexRepository,
            ProductRepository productRepository,
            PolicyRepository policyRepository,
            ProductVersionRepository productVersionRepository,
            FileService fileService,
            InsuredListPdfBuilder insuredListPdfBuilder,
            InsuredListPdfBuilder2 insuredListPdfBuilder2,
            PreProcessService preProcessService,
            PostProcessService postProcessService,
            ProductService productService
    ) {
        this.policyIndexRepository = policyIndexRepository;
        this.productRepository = productRepository;
        this.policyRepository = policyRepository;
        this.productVersionRepository = productVersionRepository;
        this.fileService = fileService;
        this.insuredListPdfBuilder = insuredListPdfBuilder;
        this.insuredListPdfBuilder2 = insuredListPdfBuilder2;
        this.preProcessService = preProcessService;
        this.postProcessService = postProcessService;
        this.productService = productService;
    }

   @Override
    public byte[] generatePrintForm(String policyNumber, String printFormType) {
        logger.info("Generating print form. policyNumber={}, printFormType={}", policyNumber, printFormType);
        var policyIndex = policyIndexRepository
                .findByPolicyNumber(policyNumber)
                .orElseThrow(() -> {
                    ErrorModel errorModel = ErrorConstants.createErrorModel(
                        404,
                        ErrorConstants.policyNotFound(policyNumber),
                        ErrorConstants.DOMAIN_POLICY,
                        ErrorConstants.REASON_NOT_FOUND,
                        "policyNumber"
                    );
                    return new NotFoundException(errorModel);
                });
        var policy = policyRepository.findById(policyIndex.getId())
                .orElseThrow(() -> {
                    ErrorModel errorModel = ErrorConstants.createErrorModel(
                        404,
                        ErrorConstants.policyNotFoundById(policyIndex.getPublicId().toString()),
                        ErrorConstants.DOMAIN_STORAGE,
                        ErrorConstants.REASON_NOT_FOUND,
                        "policyId"
                    );
                    return new NotFoundException(errorModel);
                });

        Long policyTid = policyIndex.getTid();
        if (policyTid == null) {
            throw new NotFoundException("Policy index has no tenant");
        }
        Long pvNo = policyIndex.getProductVersionNo();
        var productVersion = productService.getProductByCodeAndVersionNo(
                policyTid, policyIndex.getProductCode(), pvNo != null ? pvNo.longValue() : null);
        logger.debug("Resolved product version. productCode={}, versionNo={}", policyIndex.getProductCode(), policyIndex.getProductVersionNo());


        // DEV TEXT already overlaid from LOB in ProductService.getProductByCodeAndVersionNo
        List<PvVar> pvVarList = productVersion.getVars() == null
                ? new ArrayList<>()
                : new ArrayList<>(productVersion.getVars());

        // 7. Runtime-контекст
        VariableContext varCtx = VariableContextImpl.builder()
                .json(policy.getPolicy())
                .pvVars(pvVarList)
                .build();

        pvVarList.forEach(
                v -> logger.debug("Processing variable: code={}, value={}", v.getVarCode(), varCtx.get(v.getVarCode()))
        );

        varCtx.getValues().forEach(
                (code, value) -> logger.debug("Processing variable: code={}, value={}", code, value)
        );

        String packageNo = varCtx.getString(StdPolicy.IO_PACKAGE_CODE);
        logger.debug("Resolved package number for policy {}: {}", policyNumber, packageNo);

        List<PvFile> parts = new ArrayList<>();
        if (productVersion.getPackages() != null) {
            for (PvPackage pvPackage : productVersion.getPackages()) {
                if (pvPackage.getCode() == null || !pvPackage.getCode().toString().equals(packageNo)) {
                    continue;
                }
                if (pvPackage.getFiles() == null) {
                    break;
                }
                for (PvFile pvFile : pvPackage.getFiles()) {
                    if (pvFile == null || !printFormType.equals(pvFile.getFileCode())) {
                        continue;
                    }
                    String renderType = pvFile.effectiveFileRenderType();
                    boolean needsFileId = PvFile.RENDER_FORM.equals(renderType)
                            || PvFile.RENDER_STATIC.equals(renderType);
                    if (needsFileId && pvFile.getFileId() == null) {
                        continue;
                    }
                    parts.add(pvFile);
                }
                break;
            }
        }

        if (parts.isEmpty()) {
            logger.warn("Print form file not found. policyNumber={}, packageNo={}, printFormType={}", policyNumber, packageNo, printFormType);
            ErrorModel errorModel = ErrorConstants.createErrorModel(
                404,
                ErrorConstants.printFormNotFound(policyNumber, printFormType),
                ErrorConstants.DOMAIN_FILE,
                ErrorConstants.REASON_NOT_FOUND,
                "printFormType"
            );
            throw new NotFoundException(errorModel);
        }

        parts.sort(Comparator.comparingInt(PvFile::effectiveFileNr));

        String stampId = readStampId(policy.getPolicy());
        byte[] stampBytes = null;
        boolean stampRequested = parts.stream().anyMatch(this::wantsStamp);
        if (stampRequested && !stampId.isBlank()) {
            stampBytes = loadStamp(stampId);
        }

        List<byte[]> pdfParts = new ArrayList<>(parts.size());
        for (PvFile part : parts) {
            String renderType = part.effectiveFileRenderType();
            logger.debug("Print part. fileCode={}, fileNr={}, fileId={}, fileRenderType={}",
                    part.getFileCode(), part.effectiveFileNr(), part.getFileId(), renderType);
            byte[] pdf = switch (renderType) {
                case PvFile.RENDER_STATIC -> fileService.getRawFile(part.getFileId());
                case PvFile.RENDER_IOLIST1 -> insuredListPdfBuilder.build(policy.getPolicy());
                case PvFile.RENDER_IOLIST2 -> insuredListPdfBuilder2.build(policy.getPolicy());
                default -> fileService.getFile(part.getFileId(), varCtx);
            };
            if (stampBytes != null && wantsStamp(part)) {
                pdf = fileService.placeStamp(
                        pdf,
                        stampBytes,
                        part.getWidth(),
                        part.getCoorX() != null ? part.getCoorX() : 0,
                        part.getCoorY() != null ? part.getCoorY() : 0,
                        part.effectivePage());
            }
            pdfParts.add(pdf);
        }

        logger.info("Print form merge. policyNumber={}, parts={}", policyNumber, pdfParts.size());
        return fileService.stampPrintFooters(fileService.mergePdfs(pdfParts), policyNumber);
    }

    /** Страница печати задана и это не NONE. */
    private boolean wantsStamp(PvFile file) {
        if (file == null || file.getWidth() == null || file.getWidth() <= 0) {
            return false;
        }
        String page = file.effectivePage();
        return PvFile.PAGE_FIRST.equals(page)
                || PvFile.PAGE_LAST.equals(page)
                || PvFile.PAGE_ALL.equals(page);
    }

    private String readStampId(String policyJson) {
        if (policyJson == null || policyJson.isBlank()) {
            return "";
        }
        try {
            JsonNode stampId = objectMapper.readTree(policyJson).path("insurer").path("stampId");
            if (stampId.isMissingNode() || stampId.isNull()) {
                return "";
            }
            return stampId.asText("").trim();
        } catch (Exception ex) {
            logger.warn("Cannot read insurer.stampId: {}", ex.getMessage());
            return "";
        }
    }

    private byte[] loadStamp(String stampId) {
        int fileId;
        try {
            long id = Long.parseLong(stampId);
            if (id <= 0 || id > Integer.MAX_VALUE) {
                throw new NumberFormatException(stampId);
            }
            fileId = (int) id;
        } catch (NumberFormatException ex) {
            throw new UnprocessableEntityException("Некорректный stampId: " + stampId);
        }
        try {
            return fileService.getRawFile(fileId);
        } catch (NotFoundException | IllegalArgumentException ex) {
            throw new UnprocessableEntityException("Файл печати не найден: " + stampId);
        }
    }
}
