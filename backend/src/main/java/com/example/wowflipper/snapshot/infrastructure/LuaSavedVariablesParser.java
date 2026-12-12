package com.example.wowflipper.snapshot.infrastructure;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the data-literal subset written by WoW's SavedVariables serializer. It never evaluates Lua.
 */
@Component
public final class LuaSavedVariablesParser {
    private static final int MAX_VALUES = 6_000_000;
    private static final Pattern EXPORT_ASSIGNMENT = Pattern.compile(
            "(?m)^\\s*WOWFLIPPER_EXPORT\\s*="
    );

    private static Map<Object, Object> castMap(Map<?, ?> map) {
        return new LinkedHashMap<>(map);
    }

    public Map<Object, Object> parseExport(String source) {
        if (source == null || source.length() > 64 * 1024 * 1024) {
            throw new IllegalArgumentException("SavedVariables file is missing or exceeds 64 MiB");
        }
        Matcher matcher = EXPORT_ASSIGNMENT.matcher(source);
        if (!matcher.find()) {
            throw new IllegalArgumentException("WOWFLIPPER_EXPORT assignment was not found");
        }

        Parser parser = new Parser(source, matcher.end());
        Object value = parser.value(0);
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("WOWFLIPPER_EXPORT must be a Lua table");
        }
        parser.skipTrivia();
        if (!parser.atEnd() && parser.peek() == ';') {
            parser.advance();
        }
        return castMap(map);
    }

    private static final class Parser {
        private final String source;
        private int index;
        private int valuesRead;

        private Parser(String source, int index) {
            this.source = source;
            this.index = index;
        }

        private static boolean isIdentifierStart(char value) {
            return Character.isLetter(value) || value == '_';
        }

        private static boolean isIdentifierPart(char value) {
            return Character.isLetterOrDigit(value) || value == '_';
        }

        private Object value(int depth) {
            if (depth > 40 || ++valuesRead > MAX_VALUES) {
                throw error("SavedVariables table exceeds parser limits");
            }
            skipTrivia();
            if (atEnd()) throw error("Unexpected end of SavedVariables file");
            char current = peek();
            if (current == '{') return table(depth + 1);
            if (current == '\"' || current == '\'') return string();
            if (current == '-' || Character.isDigit(current)) return number();
            String identifier = identifier();
            return switch (identifier) {
                case "true" -> Boolean.TRUE;
                case "false" -> Boolean.FALSE;
                case "nil" -> null;
                default -> throw error("Unsupported Lua value: " + identifier);
            };
        }

        private Map<Object, Object> table(int depth) {
            expect('{');
            Map<Object, Object> result = new LinkedHashMap<>();
            long nextArrayKey = 1;
            while (true) {
                skipTrivia();
                if (atEnd()) throw error("Unclosed Lua table");
                if (peek() == '}') {
                    advance();
                    return result;
                }

                Object key;
                Object fieldValue;
                if (peek() == '[') {
                    advance();
                    key = value(depth);
                    expect(']');
                    skipTrivia();
                    expect('=');
                    fieldValue = value(depth);
                } else if (isIdentifierStart(peek())) {
                    int savedIndex = index;
                    String name = identifier();
                    skipTrivia();
                    if (!atEnd() && peek() == '=') {
                        advance();
                        key = name;
                    } else {
                        index = savedIndex;
                        key = nextArrayKey++;
                    }
                    fieldValue = value(depth);
                } else {
                    key = nextArrayKey++;
                    fieldValue = value(depth);
                }
                if (fieldValue != null) result.put(key, fieldValue);

                skipTrivia();
                if (!atEnd() && (peek() == ',' || peek() == ';')) advance();
            }
        }

        private String string() {
            char quote = peek();
            advance();
            StringBuilder result = new StringBuilder();
            while (!atEnd()) {
                char current = peek();
                advance();
                if (current == quote) return result.toString();
                if (current != '\\') {
                    result.append(current);
                    continue;
                }
                if (atEnd()) throw error("Incomplete string escape");
                char escaped = peek();
                advance();
                switch (escaped) {
                    case 'a' -> result.append('\u0007');
                    case 'b' -> result.append('\b');
                    case 'f' -> result.append('\f');
                    case 'n' -> result.append('\n');
                    case 'r' -> result.append('\r');
                    case 't' -> result.append('\t');
                    case 'v' -> result.append('\u000b');
                    case '\\', '\'', '"' -> result.append(escaped);
                    case '\n', '\r' -> {
                        if (escaped == '\r' && !atEnd() && peek() == '\n') advance();
                        result.append('\n');
                    }
                    case 'z' -> skipWhitespace();
                    case 'x' -> result.append((char) parseHexEscape());
                    default -> {
                        if (Character.isDigit(escaped)) {
                            result.append((char) parseDecimalEscape(escaped));
                        } else {
                            throw error("Unsupported Lua string escape");
                        }
                    }
                }
            }
            throw error("Unterminated Lua string");
        }

        private int parseHexEscape() {
            if (index + 2 > source.length()) throw error("Incomplete hex escape");
            String digits = source.substring(index, index + 2);
            try {
                int value = Integer.parseInt(digits, 16);
                index += 2;
                return value;
            } catch (NumberFormatException exception) {
                throw error("Invalid hex escape");
            }
        }

        private int parseDecimalEscape(char first) {
            StringBuilder digits = new StringBuilder().append(first);
            while (digits.length() < 3 && !atEnd() && Character.isDigit(peek())) {
                digits.append(peek());
                advance();
            }
            int value = Integer.parseInt(digits.toString());
            if (value > 255) throw error("Lua decimal escape is outside byte range");
            return value;
        }

        private Number number() {
            int start = index;
            if (peek() == '-') advance();
            while (!atEnd() && Character.isDigit(peek())) advance();
            if (!atEnd() && peek() == '.') {
                advance();
                if (!atEnd() && Character.isDigit(peek())) {
                    do {
                        advance();
                    } while (!atEnd() && Character.isDigit(peek()));
                }
            }
            if (!atEnd() && (peek() == 'e' || peek() == 'E')) {
                advance();
                if (!atEnd() && (peek() == '+' || peek() == '-')) advance();
                while (!atEnd() && Character.isDigit(peek())) advance();
            }
            String token = source.substring(start, index);
            try {
                BigDecimal decimal = new BigDecimal(token);
                if (decimal.scale() <= 0) return decimal.longValueExact();
                return decimal.doubleValue();
            } catch (ArithmeticException | NumberFormatException exception) {
                throw error("Invalid or out-of-range Lua number");
            }
        }

        private String identifier() {
            if (atEnd() || !isIdentifierStart(peek())) throw error("Expected Lua identifier");
            int start = index++;
            while (!atEnd() && isIdentifierPart(peek())) index++;
            return source.substring(start, index);
        }

        private void skipTrivia() {
            while (!atEnd()) {
                if (Character.isWhitespace(peek()) || peek() == '\ufeff') {
                    advance();
                } else if (peek() == '-' && index + 1 < source.length() && source.charAt(index + 1) == '-') {
                    index += 2;
                    if (index + 1 < source.length() && source.charAt(index) == '[' && source.charAt(index + 1) == '[') {
                        index += 2;
                        int close = source.indexOf("]]", index);
                        if (close < 0) throw error("Unclosed Lua block comment");
                        index = close + 2;
                    } else {
                        while (!atEnd() && peek() != '\n') advance();
                    }
                } else {
                    return;
                }
            }
        }

        private void skipWhitespace() {
            while (!atEnd() && Character.isWhitespace(peek())) advance();
        }

        private boolean atEnd() {
            return index >= source.length();
        }

        private char peek() {
            return source.charAt(index);
        }

        private void advance() {
            index++;
        }

        private void expect(char expected) {
            skipTrivia();
            if (atEnd() || peek() != expected) throw error("Expected '" + expected + "'");
            advance();
        }

        private IllegalArgumentException error(String message) {
            return new IllegalArgumentException(message + " at character " + index);
        }
    }
}
