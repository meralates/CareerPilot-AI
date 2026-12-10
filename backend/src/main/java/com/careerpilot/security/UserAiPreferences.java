package com.careerpilot.security;

import com.careerpilot.common.AiPreferences;
import com.careerpilot.common.AnalysisLanguage;
import com.careerpilot.common.CurrentUser;
import org.springframework.stereotype.Component;

@Component
public class UserAiPreferences implements AiPreferences {

    private final AppUserRepository users;
    private final CurrentUser currentUser;

    public UserAiPreferences(AppUserRepository users, CurrentUser currentUser) {
        this.users = users;
        this.currentUser = currentUser;
    }

    @Override
    public AnalysisLanguage language() {
        return users.findById(currentUser.id()).map(AppUser::getAnalysisLanguage).orElse(AnalysisLanguage.ENGLISH);
    }
}
