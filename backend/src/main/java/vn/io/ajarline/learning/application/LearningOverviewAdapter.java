package vn.io.ajarline.learning.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.learning.contract.LearningOverviewReader;
import vn.io.ajarline.learning.infrastructure.persistence.ModuleEntity;
import vn.io.ajarline.learning.infrastructure.persistence.ModuleJpaRepository;
import vn.io.ajarline.learning.infrastructure.persistence.SeriesEntity;
import vn.io.ajarline.learning.infrastructure.persistence.SeriesJpaRepository;

import java.util.UUID;

@Component
public class LearningOverviewAdapter implements LearningOverviewReader {

    private final SeriesJpaRepository seriesRepository;
    private final ModuleJpaRepository moduleRepository;

    public LearningOverviewAdapter(SeriesJpaRepository seriesRepository,
                                   ModuleJpaRepository moduleRepository) {
        this.seriesRepository = seriesRepository;
        this.moduleRepository = moduleRepository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public String seriesOverviewOf(UUID seriesId) {
        SeriesEntity series = seriesRepository.findById(seriesId).orElseThrow(
                () -> new IllegalStateException("Series subtype row is missing for " + seriesId));
        return series.getOverviewMarkdown();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public String moduleOverviewOf(UUID moduleId) {
        ModuleEntity module = moduleRepository.findById(moduleId).orElseThrow(
                () -> new IllegalStateException("Module subtype row is missing for " + moduleId));
        return module.getOverviewMarkdown();
    }
}
