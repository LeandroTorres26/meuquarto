package com.meuquarto.profile.api;

import com.meuquarto.profile.application.ProfileEditor;
import com.meuquarto.shared.security.CurrentUserId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Editor de perfil do dono logado: o perfil é sempre o da sessão, sem id na rota nem no corpo. */
@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileEditor editor;

    public ProfileController(ProfileEditor editor) {
        this.editor = editor;
    }

    @GetMapping
    public ProfileResponse view(@CurrentUserId long userId) {
        return ProfileResponse.of(editor.view(userId));
    }

    @PutMapping
    public ProfileResponse update(@CurrentUserId long userId, @Valid @RequestBody UpdateRequest body) {
        return ProfileResponse.of(editor.update(userId, body.displayName(), body.bio(), body.slug(), body.theme()));
    }

    public record UpdateRequest(
            @NotNull @Size(max = 200) String displayName,
            @Size(max = 2000) String bio,
            @NotNull @Size(max = 64) String slug,
            @NotNull @Size(max = 30) String theme) {}

    public record ProfileResponse(String slug, String displayName, String bio, String theme,
            List<String> themes) {

        static ProfileResponse of(ProfileEditor.Editable editable) {
            return new ProfileResponse(editable.slug(), editable.displayName(), editable.bio(),
                    editable.theme(), editable.themes());
        }
    }
}
