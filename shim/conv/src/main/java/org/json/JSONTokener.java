package org.json;

/** The reader behind JSONObject and JSONArray (the Android org.json behaviour for the usual cases: numbers become
 *  Integer, Long or Double, null is JSONObject.NULL). */
public class JSONTokener {
    private final String in;
    private int pos;

    public JSONTokener(String in) { this.in = in == null ? "" : in; if (this.in.startsWith("﻿")) pos = 1; }

    public Object nextValue() throws JSONException {
        int c = nextClean();
        switch (c) {
            case -1: throw syntaxError("End of input");
            case '"': case '\'': return nextString((char) c);
            case '{': pos--; return readObject();
            case '[': pos--; return readArray();
            default: pos--; return readLiteral();
        }
    }

    private int nextClean() throws JSONException {
        while (pos < in.length()) {
            char c = in.charAt(pos++);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') continue;
            if (c == '/' && pos < in.length()) {
                char n = in.charAt(pos);
                if (n == '/') { while (pos < in.length() && in.charAt(pos) != '\n') pos++; continue; }
                if (n == '*') { int e = in.indexOf("*/", pos + 1); if (e < 0) throw syntaxError("Unterminated comment"); pos = e + 2; continue; }
            }
            if (c == '#') { while (pos < in.length() && in.charAt(pos) != '\n') pos++; continue; }
            return c;
        }
        return -1;
    }

    private String nextString(char quote) throws JSONException {
        StringBuilder b = new StringBuilder();
        while (pos < in.length()) {
            char c = in.charAt(pos++);
            if (c == quote) return b.toString();
            if (c != '\\') { b.append(c); continue; }
            if (pos == in.length()) break;
            char e = in.charAt(pos++);
            switch (e) {
                case 'u':
                    if (pos + 4 > in.length()) throw syntaxError("Unterminated escape sequence");
                    b.append((char) Integer.parseInt(in.substring(pos, pos + 4), 16));
                    pos += 4;
                    break;
                case 't': b.append('\t'); break;
                case 'b': b.append('\b'); break;
                case 'n': b.append('\n'); break;
                case 'r': b.append('\r'); break;
                case 'f': b.append('\f'); break;
                default: b.append(e);
            }
        }
        throw syntaxError("Unterminated string");
    }

    private Object readLiteral() throws JSONException {
        int st = pos;
        while (pos < in.length() && ",:]}/\\\"[{;=# \t\r\n".indexOf(in.charAt(pos)) < 0) pos++;
        String lit = in.substring(st, pos);
        if (lit.isEmpty()) throw syntaxError("Expected literal value");
        if (lit.equalsIgnoreCase("null")) return JSONObject.NULL;
        if (lit.equalsIgnoreCase("true")) return Boolean.TRUE;
        if (lit.equalsIgnoreCase("false")) return Boolean.FALSE;
        try {
            if (lit.indexOf('.') < 0 && lit.indexOf('e') < 0 && lit.indexOf('E') < 0) {
                long l = Long.parseLong(lit);
                return l == (int) l ? (Object) Integer.valueOf((int) l) : (Object) Long.valueOf(l);
            }
            return Double.valueOf(lit);
        } catch (NumberFormatException e) {
            return lit;
        }
    }

    private JSONObject readObject() throws JSONException {
        JSONObject o = new JSONObject();
        int c = nextClean();
        if (c != '{') throw syntaxError("Expected {");
        c = nextClean();
        if (c == '}') return o;
        pos--;
        while (true) {
            Object name = nextValue();
            if (!(name instanceof String)) {
                if (name == null || name == JSONObject.NULL) throw syntaxError("Names cannot be null");
                name = String.valueOf(name);
            }
            c = nextClean();
            if (c != ':' && c != '=') throw syntaxError("Expected ':' after " + name);
            if (pos < in.length() && in.charAt(pos) == '>') pos++;
            o.put((String) name, nextValue());
            c = nextClean();
            if (c == '}') return o;
            if (c != ',' && c != ';') throw syntaxError("Unterminated object");
        }
    }

    private JSONArray readArray() throws JSONException {
        JSONArray a = new JSONArray();
        int c = nextClean();
        if (c != '[') throw syntaxError("Expected [");
        c = nextClean();
        if (c == ']') return a;
        pos--;
        while (true) {
            c = nextClean();
            if (c == ',' || c == ';') { a.put((Object) JSONObject.NULL); continue; }
            if (c == ']') { a.put((Object) JSONObject.NULL); return a; }
            pos--;
            a.put(nextValue());
            c = nextClean();
            if (c == ']') return a;
            if (c != ',' && c != ';') throw syntaxError("Unterminated array");
        }
    }

    public JSONException syntaxError(String message) { return new JSONException(message + " at character " + pos + " of " + in); }

    public boolean more() { return pos < in.length(); }
    public char next() { return pos < in.length() ? in.charAt(pos++) : '\0'; }
    public void back() { if (pos > 0) pos--; }

    @Override public String toString() { return " at character " + pos + " of " + in; }
}
