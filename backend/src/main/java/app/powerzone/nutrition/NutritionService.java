package app.powerzone.nutrition;

import app.powerzone.common.ApiException;
import app.powerzone.nutrition.dto.CreateFoodRequest;
import app.powerzone.nutrition.dto.CreateMealRequest;
import app.powerzone.nutrition.dto.NutritionTargetRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Catalogo de alimentos, objetivo diario y registro de comidas. */
@Service
public class NutritionService {

    private final FoodRepository foods;
    private final MealRepository meals;
    private final NutritionTargetRepository targets;

    public NutritionService(FoodRepository foods,
                            MealRepository meals,
                            NutritionTargetRepository targets) {
        this.foods = foods;
        this.meals = meals;
        this.targets = targets;
    }

    @Transactional(readOnly = true)
    public List<Food> searchFoods(String term, long userId) {
        return foods.search(term, userId);
    }

    @Transactional
    public Food createFood(long userId, CreateFoodRequest request) {
        String category = blankToNull(request.category());
        return foods.insertCustom(
                userId,
                request.name().trim(),
                category == null ? "CUSTOM" : category.toUpperCase(),
                request.serving().trim(),
                request.calories(),
                macro(request.proteinG()),
                macro(request.carbsG()),
                macro(request.fatG()));
    }

    @Transactional
    public MealEntryResponse register(long userId, long gymId, CreateMealRequest request) {
        Food food = foods.findByIdForUser(request.foodId(), userId)
                .filter(Food::active)
                .orElseThrow(() -> ApiException.notFound(
                        "FOOD_NOT_FOUND", "No se encontro el alimento solicitado."));

        LocalDate date = request.entryDate() == null ? LocalDate.now() : request.entryDate();
        long id = meals.insert(
                gymId,
                userId,
                date,
                request.mealType(),
                food.id(),
                request.quantity(),
                blankToNull(request.notes()));

        return meals.findByIdAndUser(id, userId)
                .orElseThrow(() -> new IllegalStateException(
                        "La comida registrada no se pudo recuperar"));
    }

    @Transactional(readOnly = true)
    public DailyNutritionResponse daily(long userId, LocalDate date) {
        LocalDate target = date == null ? LocalDate.now() : date;
        List<MealEntryResponse> entries = meals.findByUserAndDate(userId, target);

        BigDecimal calories = BigDecimal.ZERO;
        BigDecimal protein = BigDecimal.ZERO;
        BigDecimal carbs = BigDecimal.ZERO;
        BigDecimal fat = BigDecimal.ZERO;
        for (MealEntryResponse entry : entries) {
            calories = calories.add(entry.calories());
            protein = protein.add(entry.proteinG());
            carbs = carbs.add(entry.carbsG());
            fat = fat.add(entry.fatG());
        }

        return new DailyNutritionResponse(
                target,
                calories,
                protein,
                carbs,
                fat,
                targets.findByUser(userId).orElse(null),
                entries);
    }

    @Transactional(readOnly = true)
    public NutritionTarget target(long userId) {
        return targets.findByUser(userId).orElse(null);
    }

    @Transactional
    public NutritionTarget saveTarget(long userId, long gymId, NutritionTargetRequest request) {
        return targets.upsert(
                gymId,
                userId,
                request.calories(),
                macro(request.proteinG()),
                macro(request.carbsG()),
                macro(request.fatG()));
    }

    @Transactional
    public void remove(long id, long userId) {
        meals.findByIdAndUser(id, userId)
                .orElseThrow(() -> ApiException.notFound(
                        "MEAL_NOT_FOUND", "No se encontro la comida solicitada."));
        meals.delete(id, userId);
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static BigDecimal macro(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
