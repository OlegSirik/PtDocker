package ru.pt.db.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.pt.db.entity.RefFileTypeEntity;

import java.util.List;

public interface RefFileTypeRepository extends JpaRepository<RefFileTypeEntity, String> {

    List<RefFileTypeEntity> findAllByOrderByCodeAsc();
}
