package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.entity.PlatformSetting;
import duka.calpectechnologies.co.ke.repository.PlatformSettingRepository;
import duka.calpectechnologies.co.ke.util.BusinessTypes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/** The shop types tenants may pick: the built-in catalog plus platform-added extras. */
@Service
@RequiredArgsConstructor
public class BusinessTypeCatalogService {

    private static final long SETTINGS_ID = 1L;

    private final PlatformSettingRepository platformSettingRepository;

    public List<String> effective() {
        String extrasJson = platformSettingRepository.findById(SETTINGS_ID)
                .map(PlatformSetting::getCustomBusinessTypes)
                .orElse(null);
        List<String> result = new ArrayList<>(BusinessTypes.CATALOG);
        for (String extra : BusinessTypes.read(extrasJson)) {
            if (result.stream().noneMatch(type -> type.equalsIgnoreCase(extra))) {
                result.add(extra);
            }
        }
        return List.copyOf(result);
    }
}
