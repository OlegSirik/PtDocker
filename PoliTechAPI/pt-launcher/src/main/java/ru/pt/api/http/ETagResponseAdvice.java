package ru.pt.api.http;

import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.ProductVersionModel;

@ControllerAdvice
public class ETagResponseAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(
            Object body,
            MethodParameter returnType,
            MediaType selectedContentType,
            Class<? extends HttpMessageConverter<?>> selectedConverterType,
            ServerHttpRequest request,
            ServerHttpResponse response) {
        Long lock = extractLock(body);
        if (lock != null) {
            response.getHeaders().setETag(ETagSupport.formatEtag(lock));
        }
        return body;
    }

    private static Long extractLock(Object body) {
        if (body instanceof ProductVersionModel p) {
            return p.getLockVersion();
        }
        if (body instanceof LobModel lob) {
            return lob.getLockVersion();
        }
        return null;
    }
}
