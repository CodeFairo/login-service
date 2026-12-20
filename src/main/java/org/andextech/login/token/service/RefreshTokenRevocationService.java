package org.andextech.login.token.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.andextech.login.token.repository.RefreshTokenRepository;

@ApplicationScoped
public class RefreshTokenRevocationService {

    @Inject
    RefreshTokenRepository refreshTokenRepository;

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void revokeFamily(String familyId, String reason) {
        refreshTokenRepository.revokeFamily(familyId, reason);
    }
}
