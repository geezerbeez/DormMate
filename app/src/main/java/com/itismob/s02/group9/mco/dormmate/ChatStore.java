package com.itismob.s02.group9.mco.dormmate;

import android.annotation.SuppressLint;
import android.content.Context;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Chat data for the UI, saved in SQLite through ChatDao.
 * The screens only talk to this class: conversation ids are Strings here,
 * the database ids are longs.
 */
public class ChatStore {
    private static ChatStore instance;

    private final Context appContext;
    private final ChatDao chatDao;
    private final Map<String, List<ChatMessage>> messageCache = new HashMap<>();

    public static synchronized ChatStore get(Context context) {
        if (instance == null) instance = new ChatStore(context.getApplicationContext());
        return instance;
    }

    private ChatStore(Context appContext) {
        this.appContext = appContext;
        chatDao = new ChatDao(appContext);
    }

    /** users.id of whoever is logged in (from Session), or -1 if nobody is. */
    public long currentUserId() {
        return Session.userId(appContext);
    }

    /** Conversations, most recent first. */
    public List<Conversation> getConversations() {
        List<Conversation> out = new ArrayList<>();
        Cursor c = chatDao.listConversations(currentUserId());
        try {
            while (c.moveToNext()) out.add(fromRow(c));
        } finally {
            c.close();
        }
        return out;
    }

    /** Null if the id is bad or the current user is not in that conversation. */
    public Conversation getConversation(String id) {
        long convId = parseId(id);
        if (convId == -1) return null;
        Cursor c = chatDao.getConversationRow(convId, currentUserId());
        try {
            return c.moveToFirst() ? fromRow(c) : null;
        } finally {
            c.close();
        }
    }

    /**
     * Returns the chat with this roommate, creating it the first time, so pressing
     * "Connect" twice reopens the same chat instead of making a duplicate.
     */
    public Conversation openChatWith(Roommate roommate) {
        long me = currentUserId();
        if (me < 0) throw new IllegalStateException("Not logged in");
        // Roommate.id is the person's users.id
        long partner = Long.parseLong(roommate.id);
        long convId = chatDao.getOrCreateConversation(me, partner);
        return getConversation(String.valueOf(convId));
    }

    /** Loads the messages from the database, oldest first. The list stays live: send() adds to it. */
    public List<ChatMessage> getMessages(String id) {
        List<ChatMessage> list = new ArrayList<>();
        long convId = parseId(id);
        if (convId != -1) {
            long me = currentUserId();
            int mySlot = chatDao.getSlot(convId, me);
            Cursor c = chatDao.listMessages(convId, me);
            try {
                int bodyCol = c.getColumnIndexOrThrow(DatabaseHelper.COL_BODY);
                int slotCol = c.getColumnIndexOrThrow(DatabaseHelper.COL_SENDER_SLOT);
                int sentCol = c.getColumnIndexOrThrow(DatabaseHelper.COL_SENT_AT);
                while (c.moveToNext()) {
                    list.add(new ChatMessage(c.getString(bodyCol),
                            c.getInt(slotCol) == mySlot, c.getLong(sentCol)));
                }
            } finally {
                c.close();
            }
        }
        messageCache.put(id, list);
        return list;
    }

    public ChatMessage send(String id, String text) {
        long convId = parseId(id);
        if (convId == -1) throw new IllegalArgumentException("Unknown conversation");
        chatDao.sendMessage(convId, currentUserId(), text);

        ChatMessage m = new ChatMessage(text.trim(), true, System.currentTimeMillis());
        List<ChatMessage> cached = messageCache.get(id);
        if (cached != null) cached.add(m);
        return m;
    }

    public void markRead(String id) {
        long convId = parseId(id);
        if (convId != -1) chatDao.markIncomingMessagesRead(convId, currentUserId());
    }

    private Conversation fromRow(Cursor c) {
        String first = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_FIRST_NAME));
        String last = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_LAST_NAME));
        String name = ((first == null ? "" : first) + " " + (last == null ? "" : last)).trim();
        if (name.isEmpty()) name = "Unknown";

        String coverKey = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_COVER_KEY));
        String phone = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_PHONE));
        String convId = String.valueOf(c.getLong(c.getColumnIndexOrThrow("id")));

        Conversation conv = new Conversation(convId, name, phone);

        // Demo students keep their photo in drawables, named by cover_key. Uploaded photos
        // ("file:...") are not supported by the chat avatar yet, so those fall back to initials.
        conv.setPhotoRes(drawableFor(coverKey));

        int body = c.getColumnIndexOrThrow("last_message");
        if (c.isNull(body)) {
            conv.update("Say hi to " + name + "!",
                    c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_CREATED_AT)), false);
        } else {
            int mySlot = c.getInt(c.getColumnIndexOrThrow("my_slot"));
            int lastSlot = c.getInt(c.getColumnIndexOrThrow("last_sender_slot"));
            conv.update(c.getString(body),
                    c.getLong(c.getColumnIndexOrThrow("last_sent_at")), lastSlot == mySlot);
        }
        conv.setUnreadCount(c.getInt(c.getColumnIndexOrThrow("unread_count")));
        return conv;
    }

    @SuppressLint("DiscouragedApi")
    private int drawableFor(String coverKey) {
        if (coverKey == null || coverKey.startsWith("file:")) return 0;
        return appContext.getResources().getIdentifier(coverKey, "drawable", appContext.getPackageName());
    }

    private static long parseId(String id) {
        if (id == null) return -1;
        try {
            return Long.parseLong(id);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
