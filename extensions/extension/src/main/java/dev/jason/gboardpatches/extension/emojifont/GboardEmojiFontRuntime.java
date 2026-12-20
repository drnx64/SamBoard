package dev.jason.gboardpatches.extension.emojifont;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/**
 * Runtime for the custom emoji font: the patched Gboard emoji renderer calls
 * {@link #override(Typeface)} on every emoji draw, and the settings screen imports
 * or resets the font file.
 *
 * <p>Privacy and scope: the imported file never leaves this device. It is stored in
 * app-private storage, is never uploaded, logged, or written to preferences beyond
 * the display name, and only affects emoji rendered inside Gboard. Emoji typed into
 * other apps keep the system font.
 */
public final class GboardEmojiFontRuntime {
    /** Hard cap for imported font files. */
    public static final int MAX_FONT_BYTES = 64 * 1024 * 1024;
    /** Minimum number of emoji-range code points for the coverage heuristic. */
    static final int MIN_EMOJI_CODEPOINTS = 100;

    private static final String TAG = "GboardPatches";
    private static final String PREF_FILE = "gboard_patches_emoji_font";
    private static final String PREF_FONT_NAME = "font_name";
    private static final String FONT_DIR = "emoji";
    private static final String FONT_FILE = "current.font";

    private static final Object LOCK = new Object();
    private static volatile boolean initialized;
    private static volatile Typeface customTypeface;
    private static volatile Context applicationContext;

    /** Seam so tests can fake the platform font loader. */
    interface FontLoader {
        Typeface load(File file);
    }

    private static volatile FontLoader fontLoader = Typeface::createFromFile;

    public enum ImportResult {
        SUCCESS,
        TOO_LARGE,
        INVALID_FONT,
        NOT_EMOJI_FONT,
        LOAD_FAILED,
    }

    private GboardEmojiFontRuntime() {
    }

    /**
     * Called from patched Gboard code on every emoji render. Returns the imported
     * typeface when one is active, otherwise the stock typeface unchanged. Fails
     * closed to stock on any problem.
     */
    public static Typeface override(Typeface current) {
        try {
            if (!initialized) {
                initialize();
            }
            Typeface custom = customTypeface;
            return custom != null ? custom : current;
        } catch (Throwable ignored) {
            return current;
        }
    }

    /** True when an imported font file is present and active. */
    public static boolean isActive(Context context) {
        File file = fontFile(context);
        return file != null && file.isFile();
    }

    /** Display name of the imported font, or null when none is active. */
    public static String activeFontName(Context context) {
        if (!isActive(context)) {
            return null;
        }
        SharedPreferences preferences = preferences(context);
        String name = preferences == null ? null
                : preferences.getString(PREF_FONT_NAME, null);
        return name == null || name.isEmpty() ? FONT_FILE : name;
    }

    /** Size in bytes of the imported font file, or -1 when none is active. */
    public static long activeFontSize(Context context) {
        File file = fontFile(context);
        return file != null && file.isFile() ? file.length() : -1;
    }

    /**
     * Validates and stores an imported font, then activates it. The previous font
     * stays active when validation or loading fails.
     */
    public static ImportResult importFont(Context context, String displayName, byte[] data) {
        if (context == null || data == null || data.length == 0) {
            return ImportResult.INVALID_FONT;
        }
        if (data.length > MAX_FONT_BYTES) {
            return ImportResult.TOO_LARGE;
        }
        ImportResult validation = validate(data);
        if (validation != ImportResult.SUCCESS) {
            return validation;
        }

        File target = fontFile(context);
        if (target == null) {
            return ImportResult.LOAD_FAILED;
        }
        File directory = target.getParentFile();
        File temporary = new File(directory, FONT_FILE + ".tmp");
        try {
            if (directory != null && !directory.isDirectory() && !directory.mkdirs()) {
                return ImportResult.LOAD_FAILED;
            }
            try (FileOutputStream output = new FileOutputStream(temporary)) {
                output.write(data);
                output.flush();
            }
            // The structure checks above are pure byte parsing; loading here proves
            // the platform accepts the file before it replaces the active font.
            Typeface loaded = fontLoader.load(temporary);
            if (loaded == null) {
                deleteQuietly(temporary);
                return ImportResult.LOAD_FAILED;
            }
            deleteQuietly(target);
            if (!temporary.renameTo(target)) {
                deleteQuietly(temporary);
                return ImportResult.LOAD_FAILED;
            }
            synchronized (LOCK) {
                customTypeface = loaded;
                initialized = true;
            }
            SharedPreferences preferences = preferences(context);
            if (preferences != null) {
                preferences.edit().putString(PREF_FONT_NAME, sanitizeName(displayName)).apply();
            }
            return ImportResult.SUCCESS;
        } catch (Throwable failure) {
            deleteQuietly(temporary);
            Log.w(TAG, "Emoji font import failed", failure);
            return ImportResult.LOAD_FAILED;
        }
    }

    /** Removes the imported font and restores stock rendering. */
    public static boolean resetFont(Context context) {
        File file = fontFile(context);
        boolean deleted = file == null || !file.exists() || file.delete();
        if (deleted) {
            synchronized (LOCK) {
                customTypeface = null;
                initialized = true;
            }
            SharedPreferences preferences = preferences(context);
            if (preferences != null) {
                preferences.edit().remove(PREF_FONT_NAME).apply();
            }
        }
        return deleted;
    }

    private static void initialize() {
        synchronized (LOCK) {
            if (initialized) {
                return;
            }
            Context context = resolveContext();
            if (context != null) {
                File file = fontFile(context);
                if (file != null && file.isFile()) {
                    try {
                        customTypeface = fontLoader.load(file);
                    } catch (Throwable failure) {
                        customTypeface = null;
                        Log.w(TAG, "Emoji font could not be loaded", failure);
                    }
                }
            }
            initialized = true;
        }
    }

    static ImportResult validate(byte[] data) {
        int offset = sfntOffset(data);
        if (offset < 0) {
            return ImportResult.INVALID_FONT;
        }
        if (!hasEmojiCoverage(data, offset)) {
            return ImportResult.NOT_EMOJI_FONT;
        }
        return ImportResult.SUCCESS;
    }

    /**
     * Returns the offset of a font directory inside {@code data}: start of file for
     * plain TTF/OTF, first font offset for TTC collections, or -1 when the magic
     * bytes are not a supported font.
     */
    static int sfntOffset(byte[] data) {
        if (data == null || data.length < 12) {
            return -1;
        }
        if (matches(data, 0, 0x00, 0x01, 0x00, 0x00)
                || matches(data, 0, 'O', 'T', 'T', 'O')
                || matches(data, 0, 't', 'r', 'u', 'e')
                || matches(data, 0, 't', 'y', 'p', '1')) {
            return 0;
        }
        if (matches(data, 0, 't', 't', 'c', 'f')) {
            if (data.length < 12) {
                return -1;
            }
            int numFonts = be32(data, 8);
            if (numFonts < 1 || numFonts > 64) {
                return -1;
            }
            int firstOffset = be32(data, 12);
            return firstOffset > 0 && firstOffset + 12 <= data.length ? firstOffset : -1;
        }
        return -1;
    }

    /** Emoji coverage heuristic over the cmap table. */
    static boolean hasEmojiCoverage(byte[] data, int fontOffset) {
        int tableCount = be16(data, fontOffset + 4);
        if (tableCount <= 0 || tableCount > 512) {
            return false;
        }
        int cmapOffset = -1;
        boolean hasGlyphData = false;
        for (int index = 0; index < tableCount; index++) {
            int record = fontOffset + 12 + index * 16;
            if (record + 16 > data.length) {
                return false;
            }
            String tag = new String(data, record, 4, StandardCharsets.US_ASCII);
            int offset = be32(data, record + 8);
            if (offset < 0 || offset + 8 > data.length) {
                continue;
            }
            if ("cmap".equals(tag)) {
                cmapOffset = offset;
            }
            if ("glyf".equals(tag) || "CFF ".equals(tag) || "CFF2".equals(tag)
                    || "CBDT".equals(tag) || "sbix".equals(tag) || "COLR".equals(tag)) {
                hasGlyphData = true;
            }
        }
        if (cmapOffset < 0 || !hasGlyphData) {
            return false;
        }
        return countEmojiCodepoints(data, cmapOffset) >= MIN_EMOJI_CODEPOINTS;
    }

    /** Counts code points in emoji blocks, requiring a well-known sentinel. */
    static int countEmojiCodepoints(byte[] data, int cmapOffset) {
        int subtableCount = be16(data, cmapOffset + 2);
        if (subtableCount <= 0 || subtableCount > 64) {
            return 0;
        }
        int total = 0;
        boolean sentinel = false;
        for (int index = 0; index < subtableCount; index++) {
            int record = cmapOffset + 4 + index * 8;
            if (record + 8 > data.length) {
                return 0;
            }
            int subtable = cmapOffset + be32(data, record + 4);
            if (subtable < 0 || subtable + 4 > data.length) {
                continue;
            }
            int format = be16(data, subtable);
            int[] result = format == 4 ? scanFormat4(data, subtable)
                    : format == 12 ? scanFormat12(data, subtable) : null;
            if (result == null) {
                continue;
            }
            total += result[0];
            sentinel |= result[1] == 1;
        }
        return sentinel ? total : 0;
    }

    /** Returns {emojiCount, hasSentinel} for a format 4 cmap subtable. */
    private static int[] scanFormat4(byte[] data, int subtable) {
        int segCountX2 = be16(data, subtable + 6);
        int segCount = segCountX2 / 2;
        if (segCount <= 0 || segCount > 4096) {
            return null;
        }
        int endCodes = subtable + 14;
        int startCodes = endCodes + segCountX2 + 2;
        if (startCodes + segCountX2 > data.length) {
            return null;
        }
        int count = 0;
        boolean sentinel = false;
        for (int segment = 0; segment < segCount; segment++) {
            int start = be16(data, startCodes + segment * 2);
            int end = be16(data, endCodes + segment * 2);
            if (end < start || end == 0xFFFF) {
                continue;
            }
            for (int code = start; code <= end && code < 0xFFFF; code++) {
                if (isEmojiCodepoint(code)) {
                    count++;
                    if (code == 0x1F600 || code == 0x1F44D) {
                        sentinel = true;
                    }
                }
            }
        }
        return new int[]{count, sentinel ? 1 : 0};
    }

    /** Returns {emojiCount, hasSentinel} for a format 12 cmap subtable. */
    private static int[] scanFormat12(byte[] data, int subtable) {
        int groupCount = be32(data, subtable + 12);
        if (groupCount <= 0 || groupCount > 65536) {
            return null;
        }
        int groups = subtable + 16;
        int count = 0;
        boolean sentinel = false;
        for (long group = 0; group < groupCount; group++) {
            int record = groups + (int) group * 12;
            if (record + 12 > data.length) {
                return null;
            }
            long start = be32(data, record) & 0xFFFFFFFFL;
            long end = be32(data, record + 4) & 0xFFFFFFFFL;
            if (end < start || end - start > 0x20000) {
                continue;
            }
            for (long code = start; code <= end; code++) {
                if (isEmojiCodepoint((int) code)) {
                    count++;
                    if (code == 0x1F600 || code == 0x1F44D) {
                        sentinel = true;
                    }
                }
            }
        }
        return new int[]{count, sentinel ? 1 : 0};
    }

    private static boolean isEmojiCodepoint(int code) {
        return (code >= 0x1F000 && code <= 0x1FAFF)
                || (code >= 0x2600 && code <= 0x27BF)
                || (code >= 0x2B00 && code <= 0x2BFF)
                || (code >= 0x1F1E6 && code <= 0x1F1FF);
    }

    private static String sanitizeName(String displayName) {
        if (displayName == null || displayName.trim().isEmpty()) {
            return FONT_FILE;
        }
        String name = displayName.trim().replace('/', '_').replace('\\', '_');
        return name.length() > 128 ? name.substring(name.length() - 128) : name;
    }

    private static File fontFile(Context context) {
        if (context == null) {
            return null;
        }
        try {
            Context base = context.getApplicationContext();
            Context resolved = base != null ? base : context;
            Context storage = resolved;
            try {
                Context directBoot = resolved.createDeviceProtectedStorageContext();
                if (directBoot != null) {
                    storage = directBoot;
                }
            } catch (Throwable noDirectBoot) {
                // Pre-N devices have no device-protected storage; use regular files.
            }
            return new File(new File(storage.getFilesDir(), FONT_DIR), FONT_FILE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static SharedPreferences preferences(Context context) {
        if (context == null) {
            return null;
        }
        try {
            return GboardPatchesSettings.openPreferences(context, PREF_FILE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    static Context resolveContext() {
        Context cached = applicationContext;
        if (cached != null) {
            return cached;
        }
        Context reflected = reflectedApplicationContext(
                "android.app.ActivityThread", "currentApplication");
        if (reflected == null) {
            reflected = reflectedApplicationContext(
                    "android.app.AppGlobals", "getInitialApplication");
        }
        if (reflected != null) {
            applicationContext = reflected;
        }
        return reflected;
    }

    private static Context reflectedApplicationContext(String className, String methodName) {
        try {
            Method method = Class.forName(className).getDeclaredMethod(methodName);
            method.setAccessible(true);
            Object application = method.invoke(null);
            if (!(application instanceof Context)) {
                return null;
            }
            Context context = (Context) application;
            Context resolved = context.getApplicationContext();
            return resolved == null ? context : resolved;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean matches(byte[] data, int offset, int... bytes) {
        if (offset + bytes.length > data.length) {
            return false;
        }
        for (int index = 0; index < bytes.length; index++) {
            if ((data[offset + index] & 0xFF) != bytes[index]) {
                return false;
            }
        }
        return true;
    }

    private static int be16(byte[] data, int offset) {
        if (offset < 0 || offset + 2 > data.length) {
            return -1;
        }
        return ((data[offset] & 0xFF) << 8) | (data[offset + 1] & 0xFF);
    }

    private static int be32(byte[] data, int offset) {
        if (offset < 0 || offset + 4 > data.length) {
            return -1;
        }
        return ((data[offset] & 0xFF) << 24) | ((data[offset + 1] & 0xFF) << 16)
                | ((data[offset + 2] & 0xFF) << 8) | (data[offset + 3] & 0xFF);
    }

    private static void deleteQuietly(File file) {
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    static void resetStateForTesting() {
        synchronized (LOCK) {
            initialized = false;
            customTypeface = null;
        }
        applicationContext = null;
        fontLoader = Typeface::createFromFile;
    }

    static void setFontLoaderForTesting(FontLoader loader) {
        fontLoader = loader == null ? Typeface::createFromFile : loader;
    }
}
