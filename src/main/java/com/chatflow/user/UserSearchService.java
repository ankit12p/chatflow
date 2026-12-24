package com.chatflow.user;

import com.chatflow.user.dto.UserSearchPageResponse;
import com.chatflow.user.dto.UserSearchResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserSearchService {

    private static final int MAX_PAGE_SIZE = 20;

    private final UserRepository userRepository;

    public UserSearchService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserSearchPageResponse search(String query, Long currentUserId, int page, int size) {
        if (query == null || query.trim().isEmpty()) {
            return new UserSearchPageResponse(List.of(), 0, size, 0, 0);
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);

        Page<User> result = userRepository.searchByUsernameOrDisplayName(
            query.trim(),
            currentUserId,
            PageRequest.of(safePage, safeSize)
        );

        List<UserSearchResult> content = result.getContent().stream()
            .map(UserSearchResult::from)
            .toList();

        return new UserSearchPageResponse(
            content,
            result.getNumber(),
            result.getSize(),
            result.getTotalElements(),
            result.getTotalPages()
        );
    }
}