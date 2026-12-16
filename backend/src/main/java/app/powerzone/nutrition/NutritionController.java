package app.powerzone.nutrition;

import app.powerzone.common.SecurityUtils;
import app.powerzone.nutrition.dto.CreateFoodRequest;
import app.powerzone.nutrition.dto.CreateMealRequest;
import app.powerzone.nutrition.dto.NutritionTargetRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/nutrition")
public class NutritionController {

    private final NutritionService service;

    public NutritionController(NutritionService service) {
        this.service = service;
    }

    @GetMapping("/foods")
    public List<Food> foods(@RequestParam(required = false) String search) {
        return service.searchFoods(search, SecurityUtils.currentUserId());
    }

    /** Crea un alimento personalizado visible solo para su autor. */
    @PostMapping("/foods")
    public ResponseEntity<Food> createFood(@Valid @RequestBody CreateFoodRequest request) {
        Food food = service.createFood(SecurityUtils.currentUserId(), request);
        return ResponseEntity.created(URI.create("/api/v1/nutrition/foods/" + food.id()))
                .body(food);
    }

    @GetMapping("/target")
    public ResponseEntity<NutritionTarget> target() {
        NutritionTarget target = service.target(SecurityUtils.currentUserId());
        return target == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(target);
    }

    @PutMapping("/target")
    public NutritionTarget saveTarget(@Valid @RequestBody NutritionTargetRequest request) {
        return service.saveTarget(
                SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), request);
    }

    @GetMapping("/daily")
    public DailyNutritionResponse daily(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.daily(SecurityUtils.currentUserId(), date);
    }

    @PostMapping("/meals")
    public ResponseEntity<MealEntryResponse> register(
            @Valid @RequestBody CreateMealRequest request) {
        MealEntryResponse response = service.register(
                SecurityUtils.currentUserId(), SecurityUtils.currentGymId(), request);
        return ResponseEntity.created(URI.create("/api/v1/nutrition/meals/" + response.id()))
                .body(response);
    }

    @DeleteMapping("/meals/{mealId}")
    public ResponseEntity<Void> remove(@PathVariable long mealId) {
        service.remove(mealId, SecurityUtils.currentUserId());
        return ResponseEntity.noContent().build();
    }
}
