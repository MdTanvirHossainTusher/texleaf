package com.tesseract.texleaf.exception;

import com.tesseract.texleaf.constant.ErrorCodes;
import org.springframework.http.HttpStatus;

public class TexleafException extends AppException {

    public TexleafException(String code, String message, HttpStatus status) {
        super(status, code, message);
    }

    // ── generic ────────────────────────────────────────────────────────────
    public static TexleafException notFound(String message) {
        return new TexleafException(ErrorCodes.NOT_FOUND, message, HttpStatus.NOT_FOUND);
    }

    public static TexleafException badRequest(String message) {
        return new TexleafException(ErrorCodes.BAD_REQUEST, message, HttpStatus.BAD_REQUEST);
    }

    public static TexleafException conflict(String message) {
        return new TexleafException(ErrorCodes.CONFLICT, message, HttpStatus.CONFLICT);
    }

    public static TexleafException unauthorized(String message) {
        return new TexleafException(ErrorCodes.UNAUTHORIZED, message, HttpStatus.UNAUTHORIZED);
    }

    public static TexleafException forbidden(String message) {
        return new TexleafException(ErrorCodes.FORBIDDEN, message, HttpStatus.FORBIDDEN);
    }

    // ── auth ───────────────────────────────────────────────────────────────
    public static TexleafException invalidCredentials() {
        return new TexleafException(ErrorCodes.INVALID_CREDENTIALS, "Invalid username or password", HttpStatus.UNAUTHORIZED);
    }

    public static TexleafException usernameTaken(String username) {
        return new TexleafException(ErrorCodes.USERNAME_TAKEN, "Username already taken: " + username, HttpStatus.CONFLICT);
    }

    public static TexleafException emailTaken(String email) {
        return new TexleafException(ErrorCodes.EMAIL_TAKEN, "Email already registered: " + email, HttpStatus.CONFLICT);
    }

    // ── project ────────────────────────────────────────────────────────────
    public static TexleafException projectNotFound(Object id) {
        return new TexleafException(ErrorCodes.PROJECT_NOT_FOUND, "Project not found: " + id, HttpStatus.NOT_FOUND);
    }

    public static TexleafException accessDenied(String required) {
        return new TexleafException(ErrorCodes.PROJECT_ACCESS_DENIED,
                "Requires " + required + " access to this project", HttpStatus.FORBIDDEN);
    }

    // ── files ──────────────────────────────────────────────────────────────
    public static TexleafException fileNotFound(String path) {
        return new TexleafException(ErrorCodes.FILE_NOT_FOUND, "File not found: " + path, HttpStatus.NOT_FOUND);
    }

    public static TexleafException fileExists(String path) {
        return new TexleafException(ErrorCodes.FILE_EXISTS, "Already exists: " + path, HttpStatus.CONFLICT);
    }

    public static TexleafException invalidPath(String path) {
        return new TexleafException(ErrorCodes.INVALID_PATH, "Invalid path: " + path, HttpStatus.BAD_REQUEST);
    }

    public static TexleafException reservedPath(String path) {
        return new TexleafException(ErrorCodes.RESERVED_PATH, "Reserved path: " + path, HttpStatus.FORBIDDEN);
    }

    // ── git ────────────────────────────────────────────────────────────────
    public static TexleafException gitError(String message) {
        return new TexleafException(ErrorCodes.GIT_ERROR, "Git error: " + message, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    public static TexleafException nothingToCommit() {
        return new TexleafException(ErrorCodes.NOTHING_TO_COMMIT,
                "Nothing to commit — working tree is clean", HttpStatus.BAD_REQUEST);
    }

    public static TexleafException unknownRevision(String sha) {
        return new TexleafException(ErrorCodes.UNKNOWN_REVISION, "Unknown revision: " + sha, HttpStatus.NOT_FOUND);
    }

    public static TexleafException noRemote() {
        return new TexleafException(ErrorCodes.NO_REMOTE, "No remote configured for this project", HttpStatus.BAD_REQUEST);
    }

    public static TexleafException invalidRemoteUrl(String url) {
        return new TexleafException(ErrorCodes.INVALID_REMOTE_URL, "Invalid remote URL: " + url, HttpStatus.BAD_REQUEST);
    }

    // ── compile ────────────────────────────────────────────────────────────
    public static TexleafException compileInProgress() {
        return new TexleafException(ErrorCodes.COMPILE_IN_PROGRESS,
                "A compile is already running for this project", HttpStatus.CONFLICT);
    }

    public static TexleafException rootFileNotFound(String path) {
        return new TexleafException(ErrorCodes.ROOT_FILE_NOT_FOUND, "Root file not found: " + path, HttpStatus.BAD_REQUEST);
    }

    public static TexleafException pdfNotFound() {
        return new TexleafException(ErrorCodes.PDF_NOT_FOUND, "No PDF yet — compile first", HttpStatus.NOT_FOUND);
    }
}
