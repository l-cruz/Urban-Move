package com.urbanmove.identity.domain.port.out;

import com.urbanmove.identity.domain.model.Credential;

/** Puerto de salida: evento UserRegistered (lo consumen user-profiles e history). */
public interface IdentityEventPublisher {

    void userRegistered(Credential credential, String fullName, String phone);
}
