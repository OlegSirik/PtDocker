package ru.pt.db.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.pt.api.dto.product.RefFormatDto;
import ru.pt.db.repository.RefFormatRepository;

import java.util.List;

@Service
public class RefFormatService {

    private final RefFormatRepository repository;

    public RefFormatService(RefFormatRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<RefFormatDto> list() {
        return repository.findAllByOrderByCodeAsc().stream()
                .map(row -> new RefFormatDto(row.getCode(), row.getName()))
                .toList();
    }
}
