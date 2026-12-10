package vn.iotstar.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
@RequiredArgsConstructor
public class UserSessions {
    private final SessionRegistry sessions;

    public void expireAfterCommit(Long userId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                for (Object principal : sessions.getAllPrincipals()) {
                    if (principal instanceof CustomUserDetails user && user.getId().equals(userId)) {
                        sessions.getAllSessions(user, false).forEach(SessionInformation::expireNow);
                    }
                }
            }
        });
    }
}
