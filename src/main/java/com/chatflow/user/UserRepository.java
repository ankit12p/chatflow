package com.chatflow.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    @Query("SELECT u FROM User u WHERE u.id <> :me ORDER BY u.id DESC")
    Page<User> findRecentUsersExcludingSelf(@Param("me") Long me, Pageable pageable);

    /**
     * Case-insensitive substring search on username OR displayName.
     * Excludes the current user (no self-suggestions).
     * Ordered by username for deterministic paging.
     *
     * Scaling note: '%term%' LIKE cannot use a B-tree index. Fine for MVP
     * (few thousand users). Production fix is Postgres pg_trgm + GIN index.
     * Also: % and _ in the query are NOT escaped — safe only because
     * user-facing queries are short and we don't parse them as regexes.
     */
    @Query("""
        SELECT u FROM User u
        WHERE u.id <> :currentUserId
          AND (LOWER(u.username) LIKE LOWER(CONCAT('%', :q, '%'))
            OR LOWER(u.displayName) LIKE LOWER(CONCAT('%', :q, '%')))
        ORDER BY u.username
    """)
    Page<User> searchByUsernameOrDisplayName(
        @Param("q") String q,
        @Param("currentUserId") Long currentUserId,
        Pageable pageable
    );
}