package app.powerzone.library;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Biblioteca de ejercicios: catalogo, buscador y guias multimedia. Es de
 * lectura para cualquier usuario autenticado.
 */
@RestController
@RequestMapping("/api/v1/exercises")
public class ExerciseLibraryController {

    private final ExerciseLibraryService service;

    public ExerciseLibraryController(ExerciseLibraryService service) {
        this.service = service;
    }

    @GetMapping
    public List<LibraryExercise> search(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String muscleGroup,
            @RequestParam(required = false) String equipment,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String category) {
        return service.search(search, muscleGroup, equipment, difficulty, category);
    }

    @GetMapping("/categories")
    public List<String> categories() {
        return service.categories();
    }

    @GetMapping("/facets")
    public ExerciseFacets facets(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String muscleGroup,
            @RequestParam(required = false) String equipment,
            @RequestParam(required = false) String difficulty,
            @RequestParam(required = false) String category) {
        return service.facets(search, muscleGroup, equipment, difficulty, category);
    }

    @GetMapping("/suggestions")
    public List<String> suggestions(@RequestParam(required = false) String search) {
        return service.suggestions(search);
    }

    @GetMapping("/{exerciseId}")
    public LibraryExercise detail(@PathVariable long exerciseId) {
        return service.detail(exerciseId);
    }

    @GetMapping("/{exerciseId}/guide")
    public ExerciseGuide guide(@PathVariable long exerciseId) {
        return service.guide(exerciseId);
    }
}
