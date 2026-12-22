package br.com.francoscorporation.loteria.engine;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Confere o estudo futuro sem usar org.json nem classes do android.jar na JVM. */
public class ConfirmationAssetTest {
    @Test
    public void assetDeConfirmacaoFoiCopiadoIntegralmente() throws Exception {
        byte[] bytes = Files.readAllBytes(Paths.get("src/main/assets/confirmacao-futura.json"));
        assertEquals("863f8bb7e7ff10544f282a4c2c07385f340abcada3f0827548041c63341e557b",
                sha256(bytes));
        String json = new String(bytes, StandardCharsets.UTF_8);
        assertTrue(json.contains("\"megasena\""));
        assertTrue(json.contains("\"lotofacil\""));
        assertTrue(json.contains("\"lotomania\""));
        assertTrue(json.contains("\"diadesorte\""));
        assertTrue(json.contains("0.6056338028169014"));
        assertTrue(json.contains("9.044117647058824"));
        assertTrue(json.contains("10.205479452054794"));
        assertTrue(json.contains("1.5687203791469195"));
        assertTrue(json.contains("-0.2687842810462612"));
        assertTrue(json.contains("0.26366578896801446"));
    }

    private static String sha256(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder hex = new StringBuilder();
        for (byte value : digest) hex.append(String.format("%02x", value & 0xff));
        return hex.toString();
    }
}
