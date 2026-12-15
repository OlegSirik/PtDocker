package ru.pt.db.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.pt.db.entity.RefFormatEntity;

import java.util.List;

public interface RefFormatRepository extends JpaRepository<RefFormatEntity, String> {

    List<RefFormatEntity> findAllByOrderByCodeAsc();
}
