package edu.hitsz.account;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Keeps the active account and encrypted session in the local database. */
final class AccountSessionStore extends SQLiteOpenHelper {
    private static final String KEY_ALIAS = "aircraftwar.account.session";

    AccountSessionStore(Context context) {
        super(context.getApplicationContext(), "account-session.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE active_session (slot INTEGER PRIMARY KEY CHECK(slot=1),"
                + " origin TEXT NOT NULL, account_id INTEGER NOT NULL, username TEXT NOT NULL,"
                + " iv BLOB NOT NULL, token BLOB NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Unsupported session schema");
    }

    void save(AccountClient.Session session) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key(true));
        cipher.updateAAD(session.owner().getBytes(StandardCharsets.UTF_8));
        ContentValues row = new ContentValues();
        row.put("slot", 1);
        row.put("origin", session.origin);
        row.put("account_id", session.id);
        row.put("username", session.username);
        row.put("iv", cipher.getIV());
        row.put("token", cipher.doFinal(session.token.getBytes(StandardCharsets.UTF_8)));
        if (getWritableDatabase().insertWithOnConflict(
                "active_session", null, row, SQLiteDatabase.CONFLICT_REPLACE) == -1) {
            throw new IllegalStateException("Could not save session");
        }
    }

    AccountClient.Session load() throws Exception {
        try (Cursor row = getReadableDatabase().rawQuery(
                "SELECT origin,account_id,username,iv,token FROM active_session WHERE slot=1", null)) {
            if (!row.moveToFirst()) return null;
            String origin = row.getString(0);
            long id = row.getLong(1);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(false), new GCMParameterSpec(128, row.getBlob(3)));
            cipher.updateAAD(AccountClient.owner(origin, id).getBytes(StandardCharsets.UTF_8));
            String token = new String(cipher.doFinal(row.getBlob(4)), StandardCharsets.UTF_8);
            return new AccountClient.Session(origin, id, row.getString(2), token);
        }
    }

    void clear() {
        getWritableDatabase().delete("active_session", null, null);
    }

    private static SecretKey key(boolean create) throws Exception {
        KeyStore keys = KeyStore.getInstance("AndroidKeyStore");
        keys.load(null);
        SecretKey key = (SecretKey) keys.getKey(KEY_ALIAS, null);
        if (key != null || !create) return key;
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build());
        return generator.generateKey();
    }
}
