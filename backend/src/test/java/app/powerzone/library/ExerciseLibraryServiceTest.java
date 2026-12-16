package app.powerzone.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import app.powerzone.common.ApiException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ExerciseLibraryServiceTest {

    @Mock
    private ExerciseLibraryRepository repository;

    private ExerciseLibraryService service;

    @BeforeEach
    void setUp() {
        service = new ExerciseLibraryService(repository);
    }

    @Test
    @DisplayName("delega el buscador con todos los filtros")
    void searchesWithFilters() {
        when(repository.search("press", "CHEST", "BARBELL", "INTERMEDIATE", "STRENGTH"))
                .thenReturn(List.of(exercise(true)));

        var result = service.search("press", "CHEST", "BARBELL", "INTERMEDIATE", "STRENGTH");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Press banca");
    }

    @Test
    @DisplayName("oculta ejercicios inactivos en el detalle")
    void hidesInactiveExercise() {
        when(repository.findById(10L)).thenReturn(Optional.of(exercise(false)));

        assertThatThrownBy(() -> service.detail(10L))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo("EXERCISE_NOT_FOUND"));
    }

    @Test
    @DisplayName("informa cuando el ejercicio no tiene guia")
    void reportsMissingGuide() {
        when(repository.findById(10L)).thenReturn(Optional.of(exercise(true)));
        when(repository.findGuide(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.guide(10L))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo("GUIDE_NOT_FOUND"));
    }

    private static LibraryExercise exercise(boolean active) {
        return new LibraryExercise(10L, "Press banca", "CHEST", "BARBELL",
                "INTERMEDIATE", "Empuje horizontal", "STRENGTH",
                "chest,barbell", active, true, null);
    }
}
