package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

public class ChatDao {
    // One row per conversation, seen from the viewer's side. Placeholders: 4x viewer id.
    // Columns: id, created_at, my_slot, partner_id, firebase_uid, first_name, last_name, phone,
    //          last_message, last_sent_at, last_sender_slot, unread_count
    private static final String INBOX_SQL =
            "SELECT c.id, c.created_at, "
            + "CASE WHEN c.user_one_id = ? THEN 1 ELSE 2 END AS my_slot, "
            + "u.id AS partner_id, u.firebase_uid, u.first_name, u.last_name, u.phone, "
            + "m.body AS last_message, m.sent_at AS last_sent_at, m.sender_slot AS last_sender_slot, "
            + "(SELECT COUNT(*) FROM messages x WHERE x.conversation_id = c.id "
            + "AND x.read_at IS NULL "
            + "AND x.sender_slot = CASE WHEN c.user_one_id = ? THEN 2 ELSE 1 END) AS unread_count "
            + "FROM conversations c "
            + "JOIN users u ON u.id = CASE WHEN c.user_one_id = ? "
            + "THEN c.user_two_id ELSE c.user_one_id END "
            + "LEFT JOIN messages m ON m.id = ("
            + "SELECT id FROM messages WHERE conversation_id = c.id "
            + "ORDER BY sent_at DESC, id DESC LIMIT 1) "
            + "WHERE (c.user_one_id = ? OR c.user_two_id = ?)";

    private final DatabaseHelper helper;
    public ChatDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    // Finds OR Create
    public long getOrCreateConversation(long firstUserId, long secondUserId) {
        if (firstUserId == secondUserId) {
            throw new IllegalArgumentException("Cannot chat with yourself");
        }
        long userOne = Math.min(firstUserId, secondUserId);
        long userTwo = Math.max(firstUserId, secondUserId);

        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            long conversationId = findConversationId(db, userOne, userTwo);

            if (conversationId == -1) {
                ContentValues values = new ContentValues();
                values.put(DatabaseHelper.COL_USER_ONE_ID, userOne);
                values.put(DatabaseHelper.COL_USER_TWO_ID, userTwo);
                values.put(DatabaseHelper.COL_CREATED_AT, System.currentTimeMillis());
                conversationId = db.insertOrThrow(DatabaseHelper.TABLE_CONVERSATIONS, null, values);
            }

            db.setTransactionSuccessful();
            return conversationId;
        } finally {
            db.endTransaction();
        }
    }

    // Inbox: one row per conversation with the other person's name, the last message
    // and the unread count. Newest activity first
    public Cursor listConversations(long userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String sql = INBOX_SQL
                + " ORDER BY COALESCE(m.sent_at, c.created_at) DESC, c.id DESC";
        return db.rawQuery(sql, idArgs(userId, null));
    }

    // Same row as the inbox, for one conversation. Empty cursor if userId is not in it
    public Cursor getConversationRow(long conversationId, long userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.rawQuery(INBOX_SQL + " AND c.id = ?", idArgs(userId, conversationId));
    }

    // Saves a message from senderId. Throws if senderId is not in this conversation
    public long sendMessage(long conversationId, long senderId, String body) {
        if (body == null || body.trim().isEmpty()) {
            throw new IllegalArgumentException("Message is empty");
        }

        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_CONVERSATION_ID, conversationId);
        values.put(DatabaseHelper.COL_SENDER_SLOT, getSlot(db, conversationId, senderId));
        values.put(DatabaseHelper.COL_BODY, body.trim());
        values.put(DatabaseHelper.COL_SENT_AT, System.currentTimeMillis());
        return db.insertOrThrow(DatabaseHelper.TABLE_MESSAGES, null, values);
    }

    // Oldest message first. Throws if userId is not in this conversation
    public Cursor listMessages(long conversationId, long userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        getSlot(db, conversationId, userId);

        return db.query(DatabaseHelper.TABLE_MESSAGES, null,
                "conversation_id = ?", new String[]{String.valueOf(conversationId)},
                null, null, "sent_at, id");
    }

    // Marks every message the OTHER person sent as read. Returns how many were updated
    public int markIncomingMessagesRead(long conversationId, long readerId) {
        SQLiteDatabase db = helper.getWritableDatabase();
        int senderSlot = otherSlot(getSlot(db, conversationId, readerId));
        long now = System.currentTimeMillis();

        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_READ_AT, now);

        // "sent_at <= now" keeps the table rule read_at >= sent_at true
        return db.update(DatabaseHelper.TABLE_MESSAGES, values,
                "conversation_id = ? AND sender_slot = ? AND read_at IS NULL AND sent_at <= ?",
                new String[]{String.valueOf(conversationId), String.valueOf(senderSlot), String.valueOf(now)});
    }

    // For the unread badge: messages from the other person that were not read yet
    public int countUnread(long conversationId, long readerId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        int senderSlot = otherSlot(getSlot(db, conversationId, readerId));

        Cursor cursor = db.rawQuery(
                "SELECT COUNT(*) FROM messages "
                        + "WHERE conversation_id = ? AND sender_slot = ? AND read_at IS NULL",
                new String[]{String.valueOf(conversationId), String.valueOf(senderSlot)});
        try {
            cursor.moveToFirst();
            return cursor.getInt(0);
        } finally {
            cursor.close();
        }
    }

    // 1 if the user is user_one of the conversation, 2 if user_two. Throws if not in it
    public int getSlot(long conversationId, long userId) {
        return getSlot(helper.getReadableDatabase(), conversationId, userId);
    }


    private String[] idArgs(long userId, Long conversationId) {
        String id = String.valueOf(userId);
        if (conversationId == null) {
            return new String[]{id, id, id, id, id};
        }
        return new String[]{id, id, id, id, id, String.valueOf(conversationId)};
    }

    // Returns the conversation id, or -1 if the two users have no chat yet
    private long findConversationId(SQLiteDatabase db, long userOne, long userTwo) {
        Cursor cursor = db.query(DatabaseHelper.TABLE_CONVERSATIONS, new String[]{"id"},
                "user_one_id = ? AND user_two_id = ?",
                new String[]{String.valueOf(userOne), String.valueOf(userTwo)},
                null, null, null);
        try {
            if (cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
            return -1;
        } finally {
            cursor.close();
        }
    }

    private int getSlot(SQLiteDatabase db, long conversationId, long userId) {
        String id = String.valueOf(userId);
        Cursor cursor = db.query(DatabaseHelper.TABLE_CONVERSATIONS, new String[]{"user_one_id"},
                "id = ? AND (user_one_id = ? OR user_two_id = ?)",
                new String[]{String.valueOf(conversationId), id, id},
                null, null, null);
        try {
            if (!cursor.moveToFirst()) {
                throw new IllegalArgumentException("User is not in this conversation");
            }
            if (cursor.getLong(0) == userId) {
                return 1;
            }
            return 2;
        } finally {
            cursor.close();
        }
    }

    private int otherSlot(int slot) {
        if (slot == 1) {
            return 2;
        }
        return 1;
    }
}
