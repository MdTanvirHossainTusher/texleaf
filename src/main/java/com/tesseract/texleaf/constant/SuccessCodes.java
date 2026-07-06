package com.tesseract.texleaf.constant;

public interface SuccessCodes {
    // Auth
    String USER_REGISTERED    = "USER_REGISTERED";
    String LOGIN_SUCCESS      = "LOGIN_SUCCESS";
    String USER_FETCHED       = "USER_FETCHED";

    // Project
    String PROJECT_CREATED    = "PROJECT_CREATED";
    String PROJECT_CLONED     = "PROJECT_CLONED";
    String PROJECTS_FETCHED   = "PROJECTS_FETCHED";
    String PROJECT_FETCHED    = "PROJECT_FETCHED";
    String PROJECT_UPDATED    = "PROJECT_UPDATED";
    String PROJECT_DELETED    = "PROJECT_DELETED";
    String MEMBER_ADDED       = "MEMBER_ADDED";
    String MEMBER_REMOVED     = "MEMBER_REMOVED";
    String MEMBERS_FETCHED    = "MEMBERS_FETCHED";

    // Files
    String FILE_TREE_FETCHED  = "FILE_TREE_FETCHED";
    String FILE_FETCHED       = "FILE_FETCHED";
    String FILE_SAVED         = "FILE_SAVED";
    String FILE_CREATED       = "FILE_CREATED";
    String FILE_DELETED       = "FILE_DELETED";
    String FILE_RENAMED       = "FILE_RENAMED";
    String FILE_UPLOADED      = "FILE_UPLOADED";

    // Git
    String GIT_STATUS_FETCHED = "GIT_STATUS_FETCHED";
    String GIT_LOG_FETCHED    = "GIT_LOG_FETCHED";
    String COMMIT_CREATED     = "COMMIT_CREATED";
    String DIFF_FETCHED       = "DIFF_FETCHED";
    String REVERTED           = "REVERTED";
    String BRANCHES_FETCHED   = "BRANCHES_FETCHED";
    String BRANCH_CREATED     = "BRANCH_CREATED";
    String BRANCH_SWITCHED    = "BRANCH_SWITCHED";
    String REMOTE_FETCHED     = "REMOTE_FETCHED";
    String REMOTE_SET         = "REMOTE_SET";
    String CREDENTIALS_SAVED  = "CREDENTIALS_SAVED";
    String CREDENTIALS_CLEARED = "CREDENTIALS_CLEARED";
    String PUSHED             = "PUSHED";
    String PULLED             = "PULLED";

    // Compile
    String COMPILE_FINISHED   = "COMPILE_FINISHED";

    // Chat
    String CHAT_FETCHED       = "CHAT_FETCHED";
}
