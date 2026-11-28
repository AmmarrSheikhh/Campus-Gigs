package com.campusgigs.controller;

import com.campusgigs.controller.dto.AuthDtos.*;
import com.campusgigs.service.ProfileService;
import io.javalin.Javalin;

public final class ProfileController {
    public ProfileController(Javalin app, ProfileService profiles) {
        app.get("/api/freelancer/profile", ctx -> {
            try {
                Integer userId = ctx.sessionAttribute("userId");
                var freelancer = profiles.getProfile(userId);
                ctx.json(new FreelancerProfileView(freelancer.getBio(),
                        freelancer.getHourlyRate(), freelancer.getSkills().stream()
                        .sorted((left, right) -> String.CASE_INSENSITIVE_ORDER.compare(
                                left.getSkillName(), right.getSkillName()))
                        .map(skill -> new SkillView(skill.getSkillId(), skill.getSkillName()))
                        .toList()));
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.get("/api/freelancer/skills", ctx -> {
            try {
                Integer userId = ctx.sessionAttribute("userId");
                ctx.json(profiles.getSkills(userId).stream()
                        .map(skill -> new SkillView(skill.getSkillId(), skill.getSkillName()))
                        .toList());
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.put("/api/freelancer/profile", ctx -> {
            try {
                ProfileRequest req = ctx.bodyAsClass(ProfileRequest.class);
                if (req == null) throw new IllegalArgumentException("Request body is required");
                Integer userId = ctx.sessionAttribute("userId");
                profiles.updateProfile(userId, req.bio(), req.hourlyRate(), req.skills());
                ctx.status(204);
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.put("/api/freelancer/skills", ctx -> {
            try {
                SkillRequest req = ctx.bodyAsClass(SkillRequest.class);
                if (req == null) throw new IllegalArgumentException("Request body is required");
                Integer userId = ctx.sessionAttribute("userId");
                profiles.replaceSkills(userId, req.skills());
                ctx.status(204);
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
        app.delete("/api/freelancer/skills/{id}", ctx -> {
            try {
                Integer userId = ctx.sessionAttribute("userId");
                profiles.removeSkill(userId, Integer.parseInt(ctx.pathParam("id")));
                ctx.status(204);
            } catch (RuntimeException ex) {
                ErrorMapper.handle(ctx, ex);
            }
        });
    }
}
