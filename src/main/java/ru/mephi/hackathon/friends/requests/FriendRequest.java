package ru.mephi.hackathon.friends.requests;

record FriendRequest(long id, long senderId, long recipientId, String status) {
    static final String PENDING = "pending";
    static final String ACCEPTED = "accepted";
    static final String REJECTED = "rejected";
}
