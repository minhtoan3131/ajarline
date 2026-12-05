package vn.io.ajarline.media.application;

import org.springframework.stereotype.Component;
import vn.io.ajarline.media.contract.MediaCredit;
import vn.io.ajarline.media.contract.MediaKind;
import vn.io.ajarline.media.contract.MediaRef;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetEntity;

/**
 * The only place that builds a {@link MediaRef}. The URL, the srcset and the credit rules live here.
 */
@Component
public class MediaRefFactory {

    private final MediaFileNaming naming;
    private final MediaVariantPolicy variantPolicy;

    public MediaRefFactory(MediaFileNaming naming, MediaVariantPolicy variantPolicy) {
        this.naming = naming;
        this.variantPolicy = variantPolicy;
    }

    public MediaRef create(MediaAssetEntity asset) {
        String sha256 = asset.getSha256();
        String url;
        String srcset;
        if (asset.getKind() == MediaKind.SVG) {
            url = naming.svgUrl(sha256);
            srcset = null;
        } else {
            VariantPlan plan = variantPolicy.plan(asset.getVariantPolicy(), asset.getKind(), asset.getWidth());
            url = naming.variantUrl(sha256, plan.defaultWidth());
            srcset = naming.srcset(sha256, plan.widths());
        }
        MediaCredit credit = asset.getCredit() == null
                ? null
                : new MediaCredit(asset.getCredit(), asset.getSourceUrl());
        return new MediaRef(asset.getId(), url, srcset, asset.getWidth(), asset.getHeight(), credit);
    }
}
