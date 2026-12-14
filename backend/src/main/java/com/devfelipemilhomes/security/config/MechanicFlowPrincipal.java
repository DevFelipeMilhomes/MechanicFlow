package com.devfelipemilhomes.security.config;

import java.util.List;

public interface MechanicFlowPrincipal {

    Long getAppUserId();

    Long getProfessionalId();

    List<String> getRoleNames();
}
