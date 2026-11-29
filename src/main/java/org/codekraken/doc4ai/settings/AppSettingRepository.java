package org.codekraken.doc4ai.settings;

import org.codekraken.doc4ai.settings.domain.AppSetting;
import org.springframework.data.jpa.repository.JpaRepository;

interface AppSettingRepository extends JpaRepository<AppSetting, String> {
}
