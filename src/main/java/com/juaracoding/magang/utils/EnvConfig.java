package com.juaracoding.magang.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loader konfigurasi dan kredensial terpusat dengan urutan prioritas:
 * 1. JVM System Property (-DKEY=VALUE)
 * 2. OS Environment Variable (CI/CD Secrets / Terminal Env)
 * 3. File .env lokal di root proyek (git-ignored)
 * 4. Nilai default fallback (hanya untuk konfigurasi non-rahasia)
 */
public final class EnvConfig {

    private static final Logger logger = LoggerFactory.getLogger(EnvConfig.class);
    private static final Map<String, String> DOT_ENV_VALUES = loadDotEnv();

    private EnvConfig() {
        // Private constructor to prevent instantiation
    }

    /**
     * Mengambil nilai konfigurasi berdasarkan urutan prioritas (System Property -> OS Env -> .env -> default).
     */
    public static String get(String key, String defaultValue) {
        String value = lookupRaw(key);
        return (value != null && !value.isBlank()) ? value.trim() : defaultValue;
    }

    /**
     * Mengambil rahasia dalam format Base64 ter-encode untuk diproses oleh {@link SecurityUtil#decode(String)}.
     * Mendukung dua format di environment/.env:
     * - {@code b64Key} berisi string Base64 langsung (misal {@code USER_PASSWORD_B64})
     * - {@code plainKey} berisi plaintext standar .env / CI Secret (otomatis di-encode Base64 di runtime)
     */
    public static String getEncodedSecret(String b64Key, String plainKey) {
        String b64Value = lookupRaw(b64Key);
        if (b64Value != null && !b64Value.isBlank()) {
            return b64Value.trim();
        }
        String plainValue = lookupRaw(plainKey);
        if (plainValue != null && !plainValue.isBlank()) {
            return SecurityUtil.encode(plainValue);
        }
        return "";
    }

    private static String lookupRaw(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        String sysProp = System.getProperty(key);
        if (sysProp != null && !sysProp.isBlank()) {
            return sysProp;
        }
        String envVar = System.getenv(key);
        if (envVar != null && !envVar.isBlank()) {
            return envVar;
        }
        return DOT_ENV_VALUES.get(key);
    }

    private static Map<String, String> loadDotEnv() {
        String explicitPath = System.getProperty("env.file");
        Path envPath = (explicitPath != null && !explicitPath.isBlank())
                ? Paths.get(explicitPath.trim())
                : Paths.get(".env");

        if (!Files.isRegularFile(envPath) && (explicitPath == null || explicitPath.isBlank())) {
            Path parentFallback = Paths.get("..", ".env");
            if (Files.isRegularFile(parentFallback)) {
                envPath = parentFallback;
            }
        }

        if (!Files.isRegularFile(envPath)) {
            logger.debug("File .env tidak ditemukan di [{}]; memakai System Property / OS Environment.",
                    envPath.toAbsolutePath());
            return Collections.emptyMap();
        }

        Map<String, String> parsed = new HashMap<>();
        try {
            List<String> lines = Files.readAllLines(envPath, StandardCharsets.UTF_8);
            for (String rawLine : lines) {
                String line = rawLine.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("export ")) {
                    line = line.substring(7).trim();
                }
                int eqIdx = line.indexOf('=');
                if (eqIdx <= 0) {
                    continue;
                }
                String k = line.substring(0, eqIdx).trim();
                String v = stripSurroundingQuotes(line.substring(eqIdx + 1).trim());
                if (!k.isEmpty()) {
                    parsed.put(k, v);
                }
            }
            logger.info("Loaded {} entries from {}", parsed.size(), envPath.normalize());
        } catch (IOException e) {
            logger.warn("Gagal membaca file .env [{}]: {}", envPath, e.getMessage());
        }
        return Collections.unmodifiableMap(parsed);
    }

    private static String stripSurroundingQuotes(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }
}

