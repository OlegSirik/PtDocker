package ru.pt.api.admin;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.pt.api.dto.product.RefFileTypeDto;
import ru.pt.auth.security.UserDetailsImpl;
import ru.pt.db.service.RefFileTypeService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/{tenantCode}/admin/ref-file-types")
@SecurityRequirement(name = "bearerAuth")
public class RefFileTypeController {

    private final RefFileTypeService refFileTypeService;

    public RefFileTypeController(RefFileTypeService refFileTypeService) {
        this.refFileTypeService = refFileTypeService;
    }

    @GetMapping
    public List<RefFileTypeDto> list(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user) {
        return refFileTypeService.list();
    }
}
