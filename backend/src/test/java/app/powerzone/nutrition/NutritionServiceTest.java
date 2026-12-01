package app.powerzone.nutrition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.powerzone.common.ApiException;
import app.powerzone.nutrition.dto.CreateMealRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class NutritionServiceTest {

    @Mock
    private FoodRepository foods;
    @Mock
    private MealRepository meals;
    @Mock
    private NutritionTargetRepository targets;

    private NutritionService service;

    @BeforeEach
    void setUp() {
        service = new NutritionService(foods, meals, targets);
    }

    @Test
    @DisplayName("registra una comida con el alimento y la cantidad indicados")
    void registersMeal() {
        when(foods.findByIdForUser(3L, 5L)).thenReturn(Optional.of(food(3L)));
        when(meals.insert(1L, 5L, LocalDate.of(2026, 11, 30),
                "LUNCH", 3L, new BigDecimal("1.5"), "Con ensalada")).thenReturn(11L);
        when(meals.findByIdAndUser(11L, 5L)).thenReturn(Optional.of(entry(11L)));

        var result = service.register(5L, 1L, new CreateMealRequest(
                LocalDate.of(2026, 11, 30), "LUNCH", 3L,
                new BigDecimal("1.5"), " Con ensalada "));

        assertThat(result.id()).isEqualTo(11L);
        assertThat(result.foodName()).isEqualTo("Pechuga de pollo");
        assertThat(result.calories()).isEqualByComparingTo("248");
    }

    @Test
    @DisplayName("rechaza alimentos inexistentes")
    void rejectsUnknownFood() {
        when(foods.findByIdForUser(99L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.register(5L, 1L, new CreateMealRequest(
                null, "SNACK", 99L, BigDecimal.ONE, null)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> {
                    ApiException api = (ApiException) error;
                    assertThat(api.code()).isEqualTo("FOOD_NOT_FOUND");
                    assertThat(api.status()).isEqualTo(HttpStatus.NOT_FOUND);
                });

        verify(meals, never()).insert(anyLong(), anyLong(), any(), any(), anyLong(), any(), any());
    }

    @Test
    @DisplayName("suma calorias y macros del dia")
    void sumsDailyTotals() {
        when(meals.findByUserAndDate(5L, LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(entry(11L), entry(12L)));

        var result = service.daily(5L, LocalDate.of(2026, 11, 30));

        assertThat(result.calories()).isEqualByComparingTo("496");
        assertThat(result.proteinG()).isEqualByComparingTo("93");
        assertThat(result.entries()).hasSize(2);
    }

    @Test
    @DisplayName("no elimina comidas de otro usuario")
    void rejectsForeignRemoval() {
        when(meals.findByIdAndUser(11L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remove(11L, 5L))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo("MEAL_NOT_FOUND"));

        verify(meals, never()).delete(11L, 5L);
    }

    @Test
    @DisplayName("guarda el objetivo diario con macros por defecto en cero")
    void savesTargetWithDefaults() {
        when(targets.upsert(1L, 5L, 2200, BigDecimal.ZERO,
                new BigDecimal("250"), BigDecimal.ZERO))
                .thenReturn(new NutritionTarget(5L, 2200, BigDecimal.ZERO,
                        new BigDecimal("250"), BigDecimal.ZERO));

        var target = service.saveTarget(5L, 1L,
                new app.powerzone.nutrition.dto.NutritionTargetRequest(
                        2200, null, new BigDecimal("250"), null));

        assertThat(target.calories()).isEqualTo(2200);
        assertThat(target.carbsG()).isEqualByComparingTo("250");
        assertThat(target.proteinG()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("crea un alimento personalizado del usuario")
    void createsCustomFood() {
        when(foods.insertCustom(5L, "Batido casero", "CUSTOM", "1 vaso", 320,
                new BigDecimal("30"), new BigDecimal("20"), new BigDecimal("12")))
                .thenReturn(new Food(90L, "Batido casero", "CUSTOM", "1 vaso", 320,
                        new BigDecimal("30"), new BigDecimal("20"), new BigDecimal("12"), true));

        Food food = service.createFood(5L, new app.powerzone.nutrition.dto.CreateFoodRequest(
                " Batido casero ", null, "1 vaso", 320,
                new BigDecimal("30"), new BigDecimal("20"), new BigDecimal("12")));

        assertThat(food.id()).isEqualTo(90L);
        assertThat(food.name()).isEqualTo("Batido casero");
        assertThat(food.category()).isEqualTo("CUSTOM");
    }

    private static Food food(long id) {
        return new Food(id, "Pechuga de pollo", "PROTEIN", "100 g", 165,
                new BigDecimal("31.0"), BigDecimal.ZERO, new BigDecimal("3.6"), true);
    }

    private static MealEntryResponse entry(long id) {
        return new MealEntryResponse(id, LocalDate.of(2026, 11, 30), "LUNCH", 3L,
                "Pechuga de pollo", "100 g", new BigDecimal("1.5"),
                new BigDecimal("248"), new BigDecimal("46.5"),
                BigDecimal.ZERO, new BigDecimal("5.4"), null);
    }
}
