package com.chatflow.user;

import com.chatflow.friend.FriendshipRepository;
import com.chatflow.user.dto.UserSearchPageResponse;
import com.chatflow.user.dto.UserSearchResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class UserSearchService {

    private static final int MAX_PAGE_SIZE = 20;

    private final UserRepository userRepository;
    private final FriendshipRepository friendshipRepository;

    public UserSearchService(UserRepository userRepository, FriendshipRepository friendshipRepository) {
        this.userRepository = userRepository;
        this.friendshipRepository = friendshipRepository;
    }

    /**
     * Search users. When query is empty/blank, returns recent users (newest first, excluding self).
     * isFriend flag is always populated so the UI can show "Message" vs "Add friend".
     */
    @Transactional(readOnly = true)
    public UserSearchPageResponse search(String query, Long currentUserId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);

        boolean hasQuery = query != null && !query.trim().isEmpty();
        Page<User> result = hasQuery
            ? userRepository.searchByUsernameOrDisplayName(query.trim(), currentUserId, PageRequest.of(safePage, safeSize))
            : userRepository.findRecentUsersExcludingSelf(currentUserId, PageRequest.of(safePage, safeSize));

        Set<Long> friendIds = friendshipRepository.findFriendIdsForUser(currentUserId);

        List<UserSearchResult> content = result.getContent().stream()
            .map(u -> UserSearchResult.from(u, friendIds.contains(u.getId())))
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