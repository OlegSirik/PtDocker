package ru.pt.db.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.pt.db.entity.RefFileRenderTypeEntity;

import java.util.List;

public interface RefFileRenderTypeRepository extends JpaRepository<RefFileRenderTypeEntity, String> {

    List<RefFileRenderTypeEntity> findAllByOrderByCodeAsc();
}
