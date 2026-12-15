package ru.pt.api.admin;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.pt.api.dto.product.RefFileRenderTypeDto;
import ru.pt.auth.security.UserDetailsImpl;
import ru.pt.db.service.RefFileRenderTypeService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/{tenantCode}/admin/ref-file-render-types")
@SecurityRequirement(name = "bearerAuth")
public class RefFileRenderTypeController {

    private final RefFileRenderTypeService refFileRenderTypeService;

    public RefFileRenderTypeController(RefFileRenderTypeService refFileRenderTypeService) {
        this.refFileRenderTypeService = refFileRenderTypeService;
    }

    @GetMapping
    public List<RefFileRenderTypeDto> list(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user) {
        return refFileRenderTypeService.list();
    }
}
