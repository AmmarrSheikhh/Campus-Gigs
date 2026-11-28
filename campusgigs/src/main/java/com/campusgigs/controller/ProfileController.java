package com.campusgigs.controller;

import com.campusgigs.controller.dto.AuthDtos.ProfileRequest;
import com.campusgigs.dao.SkillRepository;
import com.campusgigs.service.ProfileService;
import io.javalin.Javalin;

public final class ProfileController {
    public ProfileController(Javalin app, ProfileService profiles, SkillRepository skills) {
        app.get("/api/freelancer/skills", ctx -> ctx.json(skills.findAll()));
        app.put("/api/freelancer/profile", ctx -> {
            try {
                ProfileRequest req = ctx.bodyAsClass(ProfileRequest.class);
                Integer userId = ctx.sessionAttribute("userId");
                if (userId == null) {
                    ctx.status(403).json(java.util.Map.of("error", "Authentication required"));
                    return;
                }
                profiles.updateProfile(userId, req.bio(), req.hourlyRate(), req.skills());
                ctx.status(204);
            } catch (Exception ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.delete("/api/freelancer/skills/{id}", ctx -> {
            Integer userId = ctx.sessionAttribute("userId");
            if (userId == null) {
                ctx.status(403).json(java.util.Map.of("error", "Authentication required"));
                return;
            }
            profiles.removeSkill(userId, Integer.parseInt(ctx.pathParam("id")));
            ctx.status(204);
        });
    }
}
