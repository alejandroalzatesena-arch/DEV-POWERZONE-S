package app.powerzone.library;

import app.powerzone.common.ApiException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reglas de consulta del catalogo de ejercicios y sus guias. */
@Service
public class ExerciseLibraryService {

    private final ExerciseLibraryRepository repository;

    public ExerciseLibraryService(ExerciseLibraryRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<LibraryExercise> search(String term,
                                        String muscleGroup,
                                        String equipment,
                                        String difficulty,
                                        String category) {
        return repository.search(term, muscleGroup, equipment, difficulty, category);
    }

    @Transactional(readOnly = true)
    public LibraryExercise detail(long exerciseId) {
        return repository.findById(exerciseId)
                .filter(LibraryExercise::active)
                .orElseThrow(() -> ApiException.notFound(
                        "EXERCISE_NOT_FOUND", "No se encontro el ejercicio solicitado."));
    }

    @Transactional(readOnly = true)
    public ExerciseGuide guide(long exerciseId) {
        detail(exerciseId);
        return repository.findGuide(exerciseId)
                .orElseThrow(() -> ApiException.notFound(
                        "GUIDE_NOT_FOUND",
                        "El ejercicio aun no tiene una guia disponible."));
    }

    @Transactional(readOnly = true)
    public List<String> categories() {
        return repository.categories();
    }

    @Transactional(readOnly = true)
    public ExerciseFacets facets(String term,
                                 String muscleGroup,
                                 String equipment,
                                 String difficulty,
                                 String category) {
        return repository.facets(term, muscleGroup, equipment, difficulty, category);
    }

    @Transactional(readOnly = true)
    public List<String> suggestions(String term) {
        return repository.suggestions(term, 6);
    }
}
