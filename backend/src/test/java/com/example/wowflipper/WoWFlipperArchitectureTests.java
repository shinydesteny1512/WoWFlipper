package com.example.wowflipper;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class WoWFlipperArchitectureTests {
  @Test
  void featureModulesHaveNoForbiddenDependencies() {
    // given
    var modules = ApplicationModules.of(WoWFlipperApplication.class);

    // when
    modules.verify();
  }
}
