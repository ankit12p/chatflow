package com.chatflow.friend;

import com.chatflow.friend.dto.FriendResponse;
import com.chatflow.friend.dto.FriendshipSuggestionResponse;
import com.chatflow.user.User;
import com.chatflow.user.UserNotFoundException;
import com.chatflow.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;
import java.util.Set;
import java.util.Map;
import java.util.HashSet;
import java.util.HashMap;
import java.util.ArrayList;

@Service
public class FriendshipService {

    private final FriendshipRepository friendshipRepository;
    private final UserRepository userRepository;

    public FriendshipService(FriendshipRepository friendshipRepository, UserRepository userRepository) {
        this.friendshipRepository = friendshipRepository;
        this.userRepository = userRepository;
    }

    /**
     * Add a friendship (idempotent). Both directions become friends immediately.
     * The pair is canonicalised (min, max id) so an (A,B) add and a (B,A) add
     * map to the same row — no duplicates possible.
     */
    @Transactional
    public FriendResponse addFriend(User me, Long otherUserId) {
        if (me.getId().equals(otherUserId)) {
            throw new IllegalArgumentException("Cannot add yourself as a friend");
        }
        User other = userRepository.findById(otherUserId)
            .orElseThrow(() -> new UserNotFoundException(otherUserId));

        User userA = me.getId() < other.getId() ? me : other;
        User userB = me.getId() < other.getId() ? other : me;

        if (!friendshipRepository.existsByUserAIdAndUserBId(userA.getId(), userB.getId())) {
            Friendship f = new Friendship();
            f.setUserA(userA);
            f.setUserB(userB);
            friendshipRepository.save(f);
        }
        return FriendResponse.from(other);
    }

    @Transactional
    public void removeFriend(User me, Long otherUserId) {
        Long aId = Math.min(me.getId(), otherUserId);
        Long bId = Math.max(me.getId(), otherUserId);
        friendshipRepository.deleteByUserAIdAndUserBId(aId, bId);
    }

    @Transactional(readOnly = true)
    public List<FriendResponse> listFriends(User me) {
        return friendshipRepository.findAllForUser(me.getId()).stream()
            .map(f -> f.getUserA().getId().equals(me.getId()) ? f.getUserB() : f.getUserA())
            .map(FriendResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public boolean areFriends(Long userId1, Long userId2) {
        Long a = Math.min(userId1, userId2);
        Long b = Math.max(userId1, userId2);
        return friendshipRepository.existsByUserAIdAndUserBId(a, b);
    }

    private static final int MAX_SUGGESTIONS = 10;

    @Transactional(readOnly = true)
    public List<FriendshipSuggestionResponse> getSuggestions(User me, int limit) {
        int safeLimit = Math.min(Math.max(1, limit), MAX_SUGGESTIONS);

        Set<Long> myFriendIds = friendshipRepository.findFriendIdsForUser(me.getId());

        // Cold-start fallback: no friends yet — suggest recent users
        if (myFriendIds.isEmpty()) {
            return userRepository.findRecentUsersExcludingSelf(me.getId(), PageRequest.of(0, safeLimit * 2))
                .stream()
                .filter(u -> !u.getId().equals(me.getId()))
                .limit(safeLimit)
                .map(u -> new FriendshipSuggestionResponse(
                    u.getId(), u.getUsername(), u.getDisplayName(), u.getAvatarUrl(),
                    0, "New to ChatFlow"
                ))
                .toList();
        }

        // Friends-of-friends: edges incident to any of my friends
        List<Friendship> edges = friendshipRepository.findEdgesIncidentTo(myFriendIds);

        Map<Long, Set<Long>> mutualsByCandidate = new HashMap<>();
        for (Friendship f : edges) {
            Long a = f.getUserA().getId();
            Long b = f.getUserB().getId();
            boolean aIsFriend = myFriendIds.contains(a);
            boolean bIsFriend = myFriendIds.contains(b);

            Long candidate;
            Long viaFriend;
            if (aIsFriend && !bIsFriend) {
                candidate = b; viaFriend = a;
            } else if (bIsFriend && !aIsFriend) {
                candidate = a; viaFriend = b;
            } else {
                continue;
            }

            if (candidate.equals(me.getId())) continue;

            mutualsByCandidate
                .computeIfAbsent(candidate, k -> new HashSet<>())
                .add(viaFriend);
        }

        // Sort by mutual count desc, tiebreak by userId asc for deterministic output
        List<Map.Entry<Long, Set<Long>>> sorted = new ArrayList<>(mutualsByCandidate.entrySet());
        sorted.sort((e1, e2) -> {
            int cmp = Integer.compare(e2.getValue().size(), e1.getValue().size());
            if (cmp != 0) return cmp;
            return Long.compare(e1.getKey(), e2.getKey());
        });

        List<Long> candidateIds = sorted.stream()
            .limit(safeLimit)
            .map(Map.Entry::getKey)
            .toList();

        if (candidateIds.isEmpty()) return List.of();

        Map<Long, User> userById = userRepository.findAllById(candidateIds).stream()
            .collect(Collectors.toMap(User::getId, u -> u));

        return sorted.stream()
            .limit(safeLimit)
            .map(e -> {
                User u = userById.get(e.getKey());
                if (u == null) return null;
                int count = e.getValue().size();
                String reason = count == 1 ? "1 mutual friend" : count + " mutual friends";
                return new FriendshipSuggestionResponse(
                    u.getId(), u.getUsername(), u.getDisplayName(), u.getAvatarUrl(),
                    count, reason
                );
            })
            .filter(r -> r != null)
            .toList();
    }
}