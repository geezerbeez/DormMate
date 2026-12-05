package com.itismob.s02.group9.mco.dormmate;

import android.content.Context;
import android.database.Cursor;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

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
    // Used until login saves a real session (matches RoommateDiscoveryFragment)
    private static final String FALLBACK_UID = "user_001";

    private static ChatStore instance;

    private final ChatDao chatDao;
    private final UsersDao usersDao;
    private final Map<String, List<ChatMessage>> messageCache = new HashMap<>();

    private long cachedUserId = -1;
    private String cachedUid = null;

    public static synchronized ChatStore get(Context context) {
        if (instance == null) instance = new ChatStore(context.getApplicationContext());
        return instance;
    }

    private ChatStore(Context appContext) {
        chatDao = new ChatDao(appContext);
        usersDao = new UsersDao(appContext);
    }

    /** users.id of whoever is logged in. */
    public synchronized long currentUserId() {
        FirebaseUser fu = FirebaseAuth.getInstance().getCurrentUser();
        String uid = fu != null ? fu.getUid() : FALLBACK_UID;
        if (cachedUserId == -1 || !uid.equals(cachedUid)) {
            cachedUserId = usersDao.getOrCreateByFirebaseUid(uid, "Me", null);
            cachedUid = uid;
        }
        return cachedUserId;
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
        long partner = usersDao.getOrCreateByFirebaseUid(roommate.id, roommate.name, null);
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

        String uid = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_FIREBASE_UID));
        String phone = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_PHONE));
        String convId = String.valueOf(c.getLong(c.getColumnIndexOrThrow("id")));

        Conversation conv = new Conversation(convId, name, phone);

        // Sample roommates still have their photo in the app resources
        Roommate sample = RoommateDataHelper.getRoommateById(uid);
        if (sample != null) conv.setPhotoRes(sample.photoRes);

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

    private static long parseId(String id) {
        if (id == null) return -1;
        try {
            return Long.parseLong(id);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
