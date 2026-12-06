package ru.pt.product.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import ru.pt.api.dto.exception.ConflictException;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.security.AuthenticatedUser;
import ru.pt.api.service.auth.AuthorizationService;
import ru.pt.api.service.product.ProductService;
import ru.pt.api.service.schema.SchemaService;
import ru.pt.auth.security.SecurityContextHelper;
import ru.pt.product.entity.LobEntity;
import ru.pt.product.repository.LobRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LobOptimisticLockTest {

    @Mock LobRepository lobRepository;
    @Mock ObjectProvider<ProductService> productServiceProvider;
    @Mock SecurityContextHelper securityContextHelper;
    @Mock AuthorizationService authService;
    @Mock SchemaService schemaService;

    @Test
    void updateThrowsConflictOnLockMismatch() {
        when(securityContextHelper.getAuthenticatedUser())
                .thenReturn(Optional.of(org.mockito.Mockito.mock(AuthenticatedUser.class)));

        LobServiceImpl service = new LobServiceImpl(
                lobRepository,
                productServiceProvider,
                new ObjectMapper(),
                securityContextHelper,
                authService,
                schemaService);

        LobEntity entity = new LobEntity();
        entity.setCode("TRAVEL");
        entity.setLockVersion(4L);
        entity.setLob("{}");
        when(lobRepository.findByCode(1L, "TRAVEL")).thenReturn(Optional.of(entity));

        LobModel incoming = new LobModel();
        incoming.setMpCode("TRAVEL");
        incoming.setMpName("Travel");
        incoming.setLockVersion(3L);

        assertThrows(ConflictException.class, () -> service.update(1L, incoming));
        verify(productServiceProvider, never()).getObject();
    }
}
