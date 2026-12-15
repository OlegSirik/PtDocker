package ru.pt.files.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.pt.files.entity.FileEntity;

import java.util.List;
import java.util.Optional;

public interface FileRepository extends JpaRepository<FileEntity, Long> {

    Optional<FileEntity> findByPublicId(String publicId);

    @Query("select f from FileEntity f where f.tid = :tId and f.id = :id")
    Optional<FileEntity> findActiveById(@Param("tId") Long tId, @Param("id") Long id);

    @Query("select f from FileEntity f where f.tid = :tId order by f.id")
    List<FileEntity> listByTenant(@Param("tId") Long tId);

    /**
     * Insert/upsert with explicit PK (bypasses {@code pt_seq} / {@code @GeneratedValue}).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            INSERT INTO pt_files (id, tid, public_id, filename, content_type, size)
            VALUES (:id, :tid, :publicId, :filename, :contentType, :size)
            ON CONFLICT (id) DO UPDATE SET
                tid = EXCLUDED.tid,
                public_id = EXCLUDED.public_id,
                filename = EXCLUDED.filename,
                content_type = EXCLUDED.content_type,
                size = EXCLUDED.size
            """, nativeQuery = true)
    void upsertWithId(
            @Param("id") Long id,
            @Param("tid") Long tid,
            @Param("publicId") String publicId,
            @Param("filename") String filename,
            @Param("contentType") String contentType,
            @Param("size") Long size);
}