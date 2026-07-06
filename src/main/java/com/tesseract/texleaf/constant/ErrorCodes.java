package com.tesseract.texleaf.constant;

public interface ErrorCodes {
    // Generic
    String VALIDATION_ERROR   = "VALIDATION_ERROR";
    String NOT_FOUND          = "NOT_FOUND";
    String CONFLICT           = "CONFLICT";
    String BAD_REQUEST        = "BAD_REQUEST";
    String UNAUTHORIZED       = "UNAUTHORIZED";
    String FORBIDDEN          = "FORBIDDEN";
    String INTERNAL_ERROR     = "INTERNAL_SERVER_ERROR";

    // Auth
    String INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    String USERNAME_TAKEN      = "USERNAME_TAKEN";
    String EMAIL_TAKEN         = "EMAIL_TAKEN";
    String INVALID_TOKEN       = "INVALID_TOKEN";

    // Project
    String PROJECT_NOT_FOUND   = "PROJECT_NOT_FOUND";
    String PROJECT_ACCESS_DENIED = "PROJECT_ACCESS_DENIED";
    String MEMBER_NOT_FOUND    = "MEMBER_NOT_FOUND";
    String INVALID_ROLE        = "INVALID_ROLE";

    // Files
    String FILE_NOT_FOUND      = "FILE_NOT_FOUND";
    String FILE_EXISTS         = "FILE_EXISTS";
    String INVALID_PATH        = "INVALID_PATH";
    String RESERVED_PATH       = "RESERVED_PATH";
    String NOT_TEXT_FILE       = "NOT_TEXT_FILE";

    // Git
    String GIT_ERROR           = "GIT_ERROR";
    String NOTHING_TO_COMMIT   = "NOTHING_TO_COMMIT";
    String UNKNOWN_REVISION    = "UNKNOWN_REVISION";
    String NO_REMOTE           = "NO_REMOTE";
    String INVALID_REMOTE_URL  = "INVALID_REMOTE_URL";

    // Compile
    String COMPILE_IN_PROGRESS = "COMPILE_IN_PROGRESS";
    String ROOT_FILE_NOT_FOUND = "ROOT_FILE_NOT_FOUND";
    String PDF_NOT_FOUND       = "PDF_NOT_FOUND";
}
