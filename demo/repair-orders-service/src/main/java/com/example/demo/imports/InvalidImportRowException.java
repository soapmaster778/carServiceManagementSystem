package com.example.demo.imports;

public class InvalidImportRowException extends RuntimeException {
    public InvalidImportRowException(int line, String message) { super("Line " + line + ": " + message); }
}
