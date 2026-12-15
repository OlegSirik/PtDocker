package ru.pt.db.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.pt.api.dto.product.RefFileRenderTypeDto;
import ru.pt.db.repository.RefFileRenderTypeRepository;

import java.util.List;

@Service
public class RefFileRenderTypeService {

    private final RefFileRenderTypeRepository repository;

    public RefFileRenderTypeService(RefFileRenderTypeRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<RefFileRenderTypeDto> list() {
        return repository.findAllByOrderByCodeAsc().stream()
                .map(row -> new RefFileRenderTypeDto(row.getCode(), row.getName()))
                .toList();
    }
}
