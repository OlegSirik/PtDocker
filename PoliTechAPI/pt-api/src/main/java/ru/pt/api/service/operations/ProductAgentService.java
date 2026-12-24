package ru.pt.api.service.operations;

import ru.pt.api.dto.operations.ProductAgentRequest;
import ru.pt.api.dto.operations.ProductAgentResponse;
import ru.pt.api.security.AuthenticatedUser;

public interface ProductAgentService {

    ProductAgentResponse chat(AuthenticatedUser user, ProductAgentRequest request);
}
