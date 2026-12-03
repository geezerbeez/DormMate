package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;

public class ChatDao {
    private final DatabaseHelper helper;

    public ChatDao(Context ctx) {
        this(new DatabaseHelper(ctx));
    }

    public ChatDao(DatabaseHelper helper) {
        this.helper = helper;
    }

    public long getOrCreateConversation(long firstUserId, long secondUserId) {
        SQLiteDatabase db = helper.getWritableDatabase();
        long userOne = Math.min(firstUserId, secondUserId);
        long userTwo = Math.max(firstUserId, secondUserId);

        db.beginTransaction();
        try {
            long conversationId;
            Cursor cursor = null;
            try {
                cursor = db.query(DatabaseHelper.TABLE_CONVERSATIONS, new String[]{DatabaseHelper.COL_ID},
                        DatabaseHelper.COL_USER_ONE_ID + " = ? AND " + DatabaseHelper.COL_USER_TWO_ID + " = ?",
                        new String[]{String.valueOf(userOne), String.valueOf(userTwo)}, null, null, null);
                if (cursor.moveToFirst()) {
                    conversationId = cursor.getLong(0);
                } else {
                    ContentValues values = new ContentValues();
                    values.put(DatabaseHelper.COL_USER_ONE_ID, userOne);
                    values.put(DatabaseHelper.COL_USER_TWO_ID, userTwo);
                    values.put(DatabaseHelper.COL_CREATED_AT, System.currentTimeMillis());
                    conversationId = db.insertOrThrow(DatabaseHelper.TABLE_CONVERSATIONS, null, values);
                }
            } finally {
                if (cursor != null) {
                    cursor.close();
                }
            }
            db.setTransactionSuccessful();
            return conversationId;
        } finally {
            db.endTransaction();
        }
    }

    public Cursor listConversations(long userId) {
        String id = String.valueOf(userId);
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.rawQuery(
                "SELECT c.*, u.id AS partner_id, u.first_name, u.last_name, u.cover_key,"
                        + " m.body AS last_message, m.sent_at AS last_sent_at"
                        + " FROM " + DatabaseHelper.TABLE_CONVERSATIONS + " c JOIN " + DatabaseHelper.TABLE_USERS + " u"
                        + " ON u.id = CASE WHEN c.user_one_id = ? THEN c.user_two_id ELSE c.user_one_id END"
                        + " LEFT JOIN " + DatabaseHelper.TABLE_MESSAGES + " m ON m.id = (SELECT id FROM " + DatabaseHelper.TABLE_MESSAGES
                        + " WHERE conversation_id = c.id ORDER BY sent_at DESC, id DESC LIMIT 1)"
                        + " WHERE c.user_one_id = ? OR c.user_two_id = ?"
                        + " ORDER BY COALESCE(m.sent_at, c.created_at) DESC, c.id DESC",
                new String[]{id, id, id});
    }

    public long sendMessage(long conversationId, long senderId, String body) {
        SQLiteDatabase db = helper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_CONVERSATION_ID, conversationId);
        values.put(DatabaseHelper.COL_SENDER_SLOT, participantSlot(db, conversationId, senderId));
        values.put(DatabaseHelper.COL_BODY, body);
        values.put(DatabaseHelper.COL_SENT_AT, System.currentTimeMillis());
        return db.insertOrThrow(DatabaseHelper.TABLE_MESSAGES, null, values);
    }

    public Cursor listMessages(long conversationId, long userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        participantSlot(db, conversationId, userId);
        return db.query(DatabaseHelper.TABLE_MESSAGES, null, DatabaseHelper.COL_CONVERSATION_ID + " = ?",
                new String[]{String.valueOf(conversationId)}, null, null, DatabaseHelper.COL_SENT_AT + ", " + DatabaseHelper.COL_ID);
    }

    public int markIncomingMessagesRead(long conversationId, long readerId) {
        SQLiteDatabase db = helper.getWritableDatabase();
        int senderSlot = 3 - participantSlot(db, conversationId, readerId);
        try (SQLiteStatement statement = db.compileStatement(
                "UPDATE " + DatabaseHelper.TABLE_MESSAGES + " SET read_at = max(?, sent_at)"
                        + " WHERE conversation_id = ? AND sender_slot = ? AND read_at IS NULL")) {
            statement.bindLong(1, System.currentTimeMillis());
            statement.bindLong(2, conversationId);
            statement.bindLong(3, senderSlot);
            return statement.executeUpdateDelete();
        }
    }

    private int participantSlot(SQLiteDatabase db, long conversationId, long userId) {
        String id = String.valueOf(userId);
        Cursor cursor = null;
        try {
            cursor = db.query(DatabaseHelper.TABLE_CONVERSATIONS, new String[]{DatabaseHelper.COL_USER_ONE_ID},
                    DatabaseHelper.COL_ID + " = ? AND (" + DatabaseHelper.COL_USER_ONE_ID + " = ? OR " + DatabaseHelper.COL_USER_TWO_ID + " = ?)",
                    new String[]{String.valueOf(conversationId), id, id}, null, null, null);
            if (!cursor.moveToFirst()) {
                throw new IllegalArgumentException("User is not in this conversation");
            }
            return cursor.getLong(0) == userId ? 1 : 2;
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

}
