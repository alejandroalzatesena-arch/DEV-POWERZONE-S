package app.powerzone.gyms;

import app.powerzone.common.ApiException;
import app.powerzone.gyms.dto.GymRequest;
import app.powerzone.gyms.dto.GymResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GymService {

    private final GymRepository gymRepository;

    public GymService(GymRepository gymRepository) {
        this.gymRepository = gymRepository;
    }

    @Transactional(readOnly = true)
    public List<GymResponse> findAll() {
        return gymRepository.findAll().stream().map(GymResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public GymResponse findById(long id) {
        return gymRepository.findById(id).map(GymResponse::from)
                .orElseThrow(() -> ApiException.notFound("GYM_NOT_FOUND", "No se encontró el gimnasio."));
    }

    @Transactional(readOnly = true)
    public GymResponse current(long gymId) {
        return findById(gymId);
    }

    @Transactional
    public GymResponse create(GymRequest request) {
        gymRepository.findBySlug(request.slug().trim().toLowerCase()).ifPresent(g -> {
            throw ApiException.conflict("GYM_SLUG_TAKEN", "Ya existe un gimnasio con ese slug.");
        });
        long id = gymRepository.insert(request);
        return findById(id);
    }

    @Transactional
    public GymResponse update(long id, GymRequest request) {
        Gym existing = gymRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("GYM_NOT_FOUND", "No se encontró el gimnasio."));
        String slug = request.slug().trim().toLowerCase();
        gymRepository.findBySlug(slug).ifPresent(other -> {
            if (other.id() != existing.id()) {
                throw ApiException.conflict("GYM_SLUG_TAKEN", "Ya existe un gimnasio con ese slug.");
            }
        });
        gymRepository.update(id, request);
        return findById(id);
    }

    @Transactional
    public GymResponse updateConfig(long id, app.powerzone.gyms.dto.GymConfigRequest request) {
        Gym existing = gymRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("GYM_NOT_FOUND", "No se encontró el gimnasio."));
        GymRequest full = new GymRequest(
                request.name(), existing.slug(), request.legalName(), request.email(), request.phone(),
                request.address(), request.city(), request.country(), request.timezone(), request.logoUrl(),
                request.primaryColor(), request.accentColor(), request.openingTime(), request.closingTime(),
                request.maxCapacity(), existing.active());
        gymRepository.update(id, full);
        return findById(id);
    }

    @Transactional(readOnly = true)
    public void assertActive(long gymId) {
        gymRepository.findActiveById(gymId)
                .orElseThrow(() -> ApiException.notFound("GYM_NOT_FOUND", "El gimnasio indicado no existe o está inactivo."));
    }
}
