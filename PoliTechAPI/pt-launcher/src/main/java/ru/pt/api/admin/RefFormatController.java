package ru.pt.api.admin;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.pt.api.dto.product.RefFormatDto;
import ru.pt.auth.security.UserDetailsImpl;
import ru.pt.db.service.RefFormatService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/{tenantCode}/admin/ref-formats")
@SecurityRequirement(name = "bearerAuth")
public class RefFormatController {

    private final RefFormatService refFormatService;

    public RefFormatController(RefFormatService refFormatService) {
        this.refFormatService = refFormatService;
    }

    @GetMapping
    public List<RefFormatDto> list(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user) {
        return refFormatService.list();
    }
}
