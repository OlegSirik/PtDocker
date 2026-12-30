package ru.pt.product.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import ru.pt.product.entity.ProductVersionEntity;

import java.util.Optional;

public interface ProductVersionRepository extends JpaRepository<ProductVersionEntity, Long> {

    @Query("select pv from ProductVersionEntity pv join ProductEntity p on pv.productId = p.id where pv.productId = :productId and pv.versionNo = :versionNo and p.tId = :tId")
    Optional<ProductVersionEntity> findByProductIdAndVersionNo(@Param("tId") Long tId,
                                                               @Param("productId") Long productId,
                                                               @Param("versionNo") Long versionNo);

    /** Published PROD snapshots for active products in one tenant and LOB. */
    @Query("""
            select p, pv
            from ProductEntity p
            join ProductVersionEntity pv
              on pv.productId = p.id
             and pv.versionNo = p.prodVersionNo
            where p.tId = :tId
              and p.lob = :lob
              and p.recordStatus = 'ACTIVE'
              and p.prodVersionNo is not null
              and pv.tid = :tId
            """)
    java.util.List<Object[]> findPublishedProductsByTenantAndLob(
            @Param("tId") Long tId,
            @Param("lob") String lob);

    @Modifying(clearAutomatically = true)
    @Query("delete from ProductVersionEntity pv where pv.productId = :productId and pv.versionNo = :versionNo and pv.tid = :tId")
    int deleteByProductIdAndVersionNo(@Param("tId") Long tId,
                                      @Param("productId") Long productId,
                                      @Param("versionNo") Long versionNo);

    @Query(value = "SELECT nextval('pt_seq')", nativeQuery = true)
    Long nextId();
}
