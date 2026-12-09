package ru.pt.db.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.pt.api.dto.product.RefFileTypeDto;
import ru.pt.db.repository.RefFileTypeRepository;

import java.util.List;

@Service
public class RefFileTypeService {

    private final RefFileTypeRepository repository;

    public RefFileTypeService(RefFileTypeRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<RefFileTypeDto> list() {
        return repository.findAllByOrderByCodeAsc().stream()
                .map(row -> new RefFileTypeDto(row.getCode(), row.getName()))
                .toList();
    }
}
