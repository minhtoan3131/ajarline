package vn.io.ajarline.media.application;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.media.contract.MediaRef;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetEntity;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetJpaRepository;

@Service
public class MediaLookupService implements MediaLookup {

    private final MediaAssetJpaRepository assets;
    private final MediaRefFactory refs;

    public MediaLookupService(MediaAssetJpaRepository assets, MediaRefFactory refs) {
        this.assets = assets;
        this.refs = refs;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(UUID mediaId) {
        return assets.existsById(mediaId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, MediaRef> refsOf(Collection<UUID> mediaIds) {
        if (mediaIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, MediaRef> found = new HashMap<>();
        for (MediaAssetEntity asset : assets.findAllById(mediaIds)) {
            found.put(asset.getId(), refs.create(asset));
        }
        return found;
    }
}
