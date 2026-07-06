package com.tesseract.texleaf.payload.response;

import com.tesseract.texleaf.model.entity.ProjectMember;

public record MemberResponse(Long userId, String username, String email, String role) {
    public static MemberResponse from(ProjectMember member) {
        return new MemberResponse(
                member.getUser().getId(),
                member.getUser().getUsername(),
                member.getUser().getEmail(),
                member.getRole().name());
    }
}
