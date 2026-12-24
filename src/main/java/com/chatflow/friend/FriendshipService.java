package com.chatflow.friend;

import com.chatflow.friend.dto.FriendResponse;
import com.chatflow.user.User;
import com.chatflow.user.UserNotFoundException;
import com.chatflow.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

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
}