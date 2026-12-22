package br.com.francoscorporation.loteria.engine;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;

/** Leitor JSON Lines sem dependências, com a mesma normalização de lib/history.js. */
public final class HistoryParser {
    private static final long MAX_SAFE_INTEGER = 9_007_199_254_740_991L;

    private HistoryParser() {}

    public static final class ParsedHistory {
        private final List<DrawRecord> records;
        private final List<String> warnings;
        private final int invalidLines;
        private final int duplicates;

        ParsedHistory(List<DrawRecord> records, List<String> warnings,
                      int invalidLines, int duplicates) {
            this.records = Collections.unmodifiableList(records);
            this.warnings = Collections.unmodifiableList(warnings);
            this.invalidLines = invalidLines;
            this.duplicates = duplicates;
        }

        public List<DrawRecord> getRecords() { return records; }
        public List<String> getWarnings() { return warnings; }
        public int getInvalidLines() { return invalidLines; }
        public int getDuplicates() { return duplicates; }
    }

    public static ParsedHistory parse(String content, Lottery config) throws IOException {
        return parse(new StringReader(content), config);
    }

    public static ParsedHistory parse(Reader input, Lottery config) throws IOException {
        BufferedReader reader = input instanceof BufferedReader
                ? (BufferedReader) input : new BufferedReader(input);
        List<DrawRecord> records = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        String line;
        int lineNumber = 0;
        while ((line = reader.readLine()) != null) {
            if (Thread.currentThread().isInterrupted()) {
                throw new CancellationException("Análise cancelada.");
            }
            lineNumber++;
            if (line.trim().isEmpty()) continue;
            try {
                Object json = new JsonParser(line).parseDocument();
                records.add(recordFromJson(json, config));
            } catch (IllegalArgumentException error) {
                warnings.add("Linha " + lineNumber + " ignorada: " + error.getMessage() + ".");
            }
        }
        List<DrawRecord> normalized = normalize(records);
        int duplicates = records.size() - normalized.size();
        int invalidLines = warnings.size();
        if (duplicates > 0) {
            warnings.add(duplicates + " registro(s) duplicado(s) idêntico(s) ignorado(s).");
        }
        return new ParsedHistory(normalized, warnings, invalidLines, duplicates);
    }

    /** Converte o formato oficial da Caixa para o mesmo registro validado do histórico. */
    public static DrawRecord parseCaixaRecord(String content, Lottery config, Long expectedNumber) {
        Object json = new JsonParser(content).parseDocument();
        if (!(json instanceof Map)) throw new IllegalArgumentException("Resposta da Caixa inválida.");
        Map<?, ?> object = (Map<?, ?>) json;
        long numero = safeInteger(object.get("numero"), "número do concurso inválido");
        if (numero < 1) throw new IllegalArgumentException("número do concurso inválido");
        if (expectedNumber != null && numero != expectedNumber) {
            throw new IllegalArgumentException("Resposta do concurso " + numero
                    + ", mas foi solicitado " + expectedNumber + ".");
        }
        Object date = object.get("dataApuracao");
        if (!(date instanceof String)) {
            throw new IllegalArgumentException("data deve estar no formato DD/MM/AAAA");
        }
        Object draw = object.get("dezenasSorteadasOrdemSorteio");
        if (draw == null) draw = object.get("listaDezenas");
        if (!(draw instanceof List)) throw invalidDraw(config);
        List<?> input = (List<?>) draw;
        int[] numbers = new int[input.size()];
        for (int index = 0; index < input.size(); index++) {
            Object value = input.get(index);
            if (value instanceof String) {
                String text = (String) value;
                if (!text.matches("\\d{1,2}")) {
                    throw new IllegalArgumentException("Resposta da Caixa sem dezenas válidas.");
                }
                value = Integer.parseInt(text);
            }
            long number = safeInteger(value, null);
            numbers[index] = (int) number;
        }
        return validateRecord(numero, (String) date, numbers, config);
    }

    public static DrawRecord validateRecord(long numero, String data, int[] dezenas,
                                            Lottery config) {
        DrawRecord record = new DrawRecord(numero, data, dezenas);
        if (dezenas == null || dezenas.length != config.getDrawSize()) {
            throw invalidDraw(config);
        }
        boolean[] present = new boolean[config.getPopulation()];
        for (int number : record.dezenasInternal()) {
            if (number < config.getMinNumber() || number > config.getMaxNumber()) {
                throw invalidDraw(config);
            }
            int index = number - config.getMinNumber();
            if (present[index]) throw invalidDraw(config);
            present[index] = true;
        }
        return record;
    }

    static long parseDate(String value) {
        if (value == null || value.length() != 10
                || value.charAt(2) != '/' || value.charAt(5) != '/'
                || !digits(value, 0, 2) || !digits(value, 3, 5)
                || !digits(value, 6, 10)) {
            throw new IllegalArgumentException("data deve estar no formato DD/MM/AAAA");
        }
        try {
            int day = Integer.parseInt(value.substring(0, 2));
            int month = Integer.parseInt(value.substring(3, 5));
            int year = Integer.parseInt(value.substring(6, 10));
            if (year < 1900) throw new IllegalArgumentException("data de concurso inválida");
            return LocalDate.of(year, month, day).toEpochDay();
        } catch (DateTimeException | NumberFormatException error) {
            throw new IllegalArgumentException("data de concurso inválida");
        }
    }

    private static boolean digits(String value, int start, int end) {
        for (int index = start; index < end; index++) {
            char character = value.charAt(index);
            if (character < '0' || character > '9') return false;
        }
        return true;
    }

    private static IllegalArgumentException invalidDraw(Lottery config) {
        return new IllegalArgumentException(config.getName() + ": são necessárias "
                + config.getDrawSize() + " dezenas distintas entre "
                + config.getMinNumber() + " e " + config.getMaxNumber());
    }

    private static DrawRecord recordFromJson(Object value, Lottery config) {
        if (!(value instanceof Map)) throw new IllegalArgumentException("registro JSON inválido");
        Map<?, ?> object = (Map<?, ?>) value;
        long numero = safeInteger(object.get("numero"), "número do concurso inválido");
        if (numero < 1) throw new IllegalArgumentException("número do concurso inválido");
        Object date = object.get("data");
        if (!(date instanceof String)) {
            throw new IllegalArgumentException("data deve estar no formato DD/MM/AAAA");
        }
        Object draw = object.get("dezenas");
        if (!(draw instanceof List)) throw invalidDraw(config);
        List<?> input = (List<?>) draw;
        int[] numbers = new int[input.size()];
        for (int index = 0; index < input.size(); index++) {
            long number = safeInteger(input.get(index), null);
            if (number < config.getMinNumber() || number > config.getMaxNumber()) {
                throw invalidDraw(config);
            }
            numbers[index] = (int) number;
        }
        return validateRecord(numero, (String) date, numbers, config);
    }

    private static long safeInteger(Object value, String message) {
        if (!(value instanceof Number)) {
            if (message != null) throw new IllegalArgumentException(message);
            throw new IllegalArgumentException("dezena inválida");
        }
        double number = ((Number) value).doubleValue();
        if (!Double.isFinite(number) || number != Math.rint(number)
                || Math.abs(number) > MAX_SAFE_INTEGER) {
            if (message != null) throw new IllegalArgumentException(message);
            throw new IllegalArgumentException("dezena inválida");
        }
        return (long) number;
    }

    private static List<DrawRecord> normalize(List<DrawRecord> input) {
        Map<Long, DrawRecord> byId = new LinkedHashMap<>();
        for (DrawRecord record : input) {
            DrawRecord previous = byId.get(record.getNumero());
            if (previous != null && !previous.equals(record)) {
                throw new IllegalArgumentException("Concurso " + record.getNumero()
                        + " tem registros conflitantes; revise o histórico.");
            }
            byId.put(record.getNumero(), record);
        }
        List<DrawRecord> normalized = new ArrayList<>(byId.values());
        normalized.sort(Comparator.comparingLong(DrawRecord::getNumero));
        for (int index = 1; index < normalized.size(); index++) {
            DrawRecord current = normalized.get(index);
            DrawRecord previous = normalized.get(index - 1);
            if (current.getEpochDay() < previous.getEpochDay()) {
                throw new IllegalArgumentException("Datas fora de ordem no concurso "
                        + current.getNumero() + "; revise o histórico.");
            }
        }
        return normalized;
    }

    /** Parser JSON completo para preservar JSON.parse sem biblioteca externa. */
    private static final class JsonParser {
        private final String source;
        private int position;

        JsonParser(String source) { this.source = source; }

        Object parseDocument() {
            skipWhitespace();
            Object value = parseValue();
            skipWhitespace();
            if (position != source.length()) fail("conteúdo após o valor");
            return value;
        }

        private Object parseValue() {
            if (position >= source.length()) fail("valor ausente");
            char character = source.charAt(position);
            switch (character) {
                case '{': return parseObject();
                case '[': return parseArray();
                case '"': return parseString();
                case 't': parseLiteral("true"); return Boolean.TRUE;
                case 'f': parseLiteral("false"); return Boolean.FALSE;
                case 'n': parseLiteral("null"); return null;
                default:
                    if (character == '-' || (character >= '0' && character <= '9')) {
                        return parseNumber();
                    }
                    fail("valor inesperado");
                    return null;
            }
        }

        private Map<String, Object> parseObject() {
            expect('{');
            LinkedHashMap<String, Object> object = new LinkedHashMap<>();
            skipWhitespace();
            if (consume('}')) return object;
            while (true) {
                skipWhitespace();
                if (position >= source.length() || source.charAt(position) != '"') {
                    fail("chave de objeto esperada");
                }
                String key = parseString();
                skipWhitespace();
                expect(':');
                skipWhitespace();
                object.put(key, parseValue());
                skipWhitespace();
                if (consume('}')) return object;
                expect(',');
            }
        }

        private List<Object> parseArray() {
            expect('[');
            ArrayList<Object> array = new ArrayList<>();
            skipWhitespace();
            if (consume(']')) return array;
            while (true) {
                skipWhitespace();
                array.add(parseValue());
                skipWhitespace();
                if (consume(']')) return array;
                expect(',');
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder result = new StringBuilder();
            while (position < source.length()) {
                char character = source.charAt(position++);
                if (character == '"') return result.toString();
                if (character < 0x20) fail("controle não escapado em texto");
                if (character != '\\') {
                    result.append(character);
                    continue;
                }
                if (position >= source.length()) fail("escape incompleto");
                char escaped = source.charAt(position++);
                switch (escaped) {
                    case '"': result.append('"'); break;
                    case '\\': result.append('\\'); break;
                    case '/': result.append('/'); break;
                    case 'b': result.append('\b'); break;
                    case 'f': result.append('\f'); break;
                    case 'n': result.append('\n'); break;
                    case 'r': result.append('\r'); break;
                    case 't': result.append('\t'); break;
                    case 'u':
                        if (position + 4 > source.length()) fail("escape Unicode incompleto");
                        int code = 0;
                        for (int count = 0; count < 4; count++) {
                            int digit = hexDigit(source.charAt(position++));
                            if (digit < 0) fail("escape Unicode inválido");
                            code = code * 16 + digit;
                        }
                        result.append((char) code);
                        break;
                    default: fail("escape inválido");
                }
            }
            fail("texto não terminado");
            return null;
        }

        private static int hexDigit(char character) {
            if (character >= '0' && character <= '9') return character - '0';
            if (character >= 'a' && character <= 'f') return character - 'a' + 10;
            if (character >= 'A' && character <= 'F') return character - 'A' + 10;
            return -1;
        }

        private static boolean isAsciiDigit(char character) {
            return character >= '0' && character <= '9';
        }

        private Double parseNumber() {
            int start = position;
            consume('-');
            if (consume('0')) {
                if (position < source.length() && isAsciiDigit(source.charAt(position))) {
                    fail("zero à esquerda");
                }
            } else {
                requireDigit();
                while (position < source.length() && isAsciiDigit(source.charAt(position))) {
                    position++;
                }
            }
            if (consume('.')) {
                requireDigit();
                while (position < source.length() && isAsciiDigit(source.charAt(position))) {
                    position++;
                }
            }
            if (position < source.length()
                    && (source.charAt(position) == 'e' || source.charAt(position) == 'E')) {
                position++;
                if (position < source.length()
                        && (source.charAt(position) == '+' || source.charAt(position) == '-')) {
                    position++;
                }
                requireDigit();
                while (position < source.length() && isAsciiDigit(source.charAt(position))) {
                    position++;
                }
            }
            try {
                return Double.parseDouble(source.substring(start, position));
            } catch (NumberFormatException error) {
                fail("número inválido");
                return null;
            }
        }

        private void requireDigit() {
            if (position >= source.length() || !isAsciiDigit(source.charAt(position))) {
                fail("dígito esperado");
            }
        }

        private void parseLiteral(String literal) {
            if (!source.regionMatches(position, literal, 0, literal.length())) {
                fail("literal inválido");
            }
            position += literal.length();
        }

        private void skipWhitespace() {
            while (position < source.length()) {
                char character = source.charAt(position);
                if (character != ' ' && character != '\t'
                        && character != '\r' && character != '\n') return;
                position++;
            }
        }

        private boolean consume(char expected) {
            if (position < source.length() && source.charAt(position) == expected) {
                position++;
                return true;
            }
            return false;
        }

        private void expect(char expected) {
            if (!consume(expected)) fail("esperado '" + expected + "'");
        }

        private void fail(String message) {
            throw new IllegalArgumentException("JSON inválido na posição " + position + ": " + message);
        }
    }
}
