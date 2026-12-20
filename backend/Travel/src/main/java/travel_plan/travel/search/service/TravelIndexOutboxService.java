package travel_plan.travel.search.service;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import travel_plan.travel.model.Travel;
import travel_plan.travel.repository.TravelRepository;
import travel_plan.travel.search.model.TravelIndexOutboxEntry;
import travel_plan.travel.search.model.TravelIndexState;
import travel_plan.travel.search.repository.TravelIndexOutboxRepository;
import travel_plan.travel.search.repository.TravelIndexStateRepository;

@Service
@RequiredArgsConstructor
public class TravelIndexOutboxService {

    private final TravelIndexOutboxRepository outboxRepository;
    private final TravelIndexStateRepository indexStateRepository;
    private final TravelRepository travelRepository;

    @Transactional
    public void enqueueIndex(UUID travelId) {
        outboxRepository.save(TravelIndexOutboxEntry.index(travelId));
    }

    @Transactional
    public void enqueueDelete(UUID travelId) {
        outboxRepository.save(TravelIndexOutboxEntry.delete(travelId));
    }

    @Transactional
    public void enqueueInitialReindexIfNeeded() {
        indexStateRepository.insertIfMissing(TravelIndexState.INDEX_NAME);
        TravelIndexState state = indexStateRepository.lockByIndexName(TravelIndexState.INDEX_NAME)
                .orElseThrow(() -> new IllegalStateException("Travel index state row was not created"));
        if (state.isReindexEnqueued()) {
            return;
        }

        int pageNumber = 0;
        Page<Travel> page;
        do {
            page = travelRepository.findAll(PageRequest.of(pageNumber++, 100));
            outboxRepository.saveAll(page.getContent().stream()
                    .map(Travel::getId)
                    .map(TravelIndexOutboxEntry::index)
                    .toList());
        } while (page.hasNext());
        state.markReindexEnqueued();
    }
}
