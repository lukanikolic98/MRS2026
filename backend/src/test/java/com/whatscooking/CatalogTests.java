package com.whatscooking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.whatscooking.config.CatalogSeeder;
import com.whatscooking.model.Ingredient;
import com.whatscooking.model.IngredientType;
import com.whatscooking.repository.AllergenRepository;
import com.whatscooking.repository.DietTypeRepository;
import com.whatscooking.repository.DishTypeRepository;
import com.whatscooking.repository.IngredientCategoryRepository;
import com.whatscooking.repository.IngredientRepository;
import com.whatscooking.repository.MealTypeRepository;
import com.whatscooking.repository.MeasurementUnitRepository;

@SpringBootTest(properties = { "spring.datasource.url=jdbc:h2:mem:catalog", "app.admin.password=TestAdmin2026" })
@AutoConfigureMockMvc
class CatalogTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private CatalogSeeder seeder;

	@Autowired
	private MealTypeRepository mealTypes;

	@Autowired
	private DishTypeRepository dishTypes;

	@Autowired
	private DietTypeRepository dietTypes;

	@Autowired
	private IngredientCategoryRepository categories;

	@Autowired
	private AllergenRepository allergens;

	@Autowired
	private MeasurementUnitRepository units;

	@Autowired
	private IngredientRepository ingredients;

	@Test
	void startsWithTheTypesCategoriesAndAllergens() {
		assertThat(mealTypes.findAll()).extracting("name").contains("Breakfast", "Lunch", "Dinner", "Main course",
				"Appetizer", "Salad", "Dessert", "Drink");
		assertThat(dishTypes.findAll()).hasSize(14).extracting("name").contains("Soup", "Stew", "Pancakes");
		assertThat(dietTypes.findAll()).extracting("name").contains("Vegetarian", "Vegan", "Lenten", "Non-lenten",
				"Pescatarian");
		assertThat(categories.findAll()).extracting("name").contains("Vegetables", "Fruit", "Meat", "Dairy",
				"Grains", "Nuts and seeds");
		assertThat(allergens.findAll()).hasSize(14).extracting("name").contains("Milk", "Gluten", "Peanuts");
		assertThat(units.findAll()).extracting("name").contains("Gram", "Kilogram", "Liter");
	}

	@Test
	@Transactional
	void everyIngredientHasACategoryUnitAndType() {
		List<Ingredient> all = ingredients.findAll();

		assertThat(all.size()).isGreaterThan(50);
		assertThat(all).allSatisfy(ingredient -> {
			assertThat(ingredient.getCategory()).isNotNull();
			assertThat(ingredient.getUnit()).isNotNull();
			assertThat(ingredient.getType()).isNotNull();
		});
	}

	@Test
	@Transactional
	void onlyBrandedIngredientsHaveADisplayColor() {
		List<Ingredient> all = ingredients.findAll();

		assertThat(all).filteredOn(i -> i.getType() == IngredientType.BRANDED).isNotEmpty()
				.allSatisfy(i -> assertThat(i.getDisplayColor()).matches("#[0-9A-Fa-f]{6}"));
		assertThat(all).filteredOn(i -> i.getType() == IngredientType.GENERIC)
				.allSatisfy(i -> assertThat(i.getDisplayColor()).isNull());
	}

	@Test
	@Transactional
	void ingredientsAreLinkedToTheirAllergens() {
		assertThat(allergensOf("Milk")).containsExactly("Milk");
		assertThat(allergensOf("Wheat flour")).containsExactly("Gluten");
		assertThat(allergensOf("Peanuts")).containsExactly("Peanuts");
		assertThat(allergensOf("Mayonnaise")).containsExactlyInAnyOrder("Eggs", "Mustard");
		assertThat(allergensOf("Nutella")).containsExactlyInAnyOrder("Nuts", "Milk", "Soy");
		assertThat(allergensOf("Rice")).isEmpty();
	}

	@Test
	void seedingAgainAddsNothing() throws Exception {
		long before = ingredients.count();

		seeder.run(null);
		seeder.run(null);

		assertThat(ingredients.count()).isEqualTo(before);
		assertThat(mealTypes.count()).isEqualTo(8);
	}

	@Test
	void theCatalogIsForLoggedInUsersAndListsEverything() throws Exception {
		mvc.perform(get("/api/catalog")).andExpect(status().isUnauthorized());

		String access = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content("{\"login\":\"admin\",\"password\":\"TestAdmin2026\"}")).andReturn().getResponse()
				.getCookie("access_token").getValue();

		mvc.perform(get("/api/catalog").cookie(new jakarta.servlet.http.Cookie("access_token", access)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.mealTypes.length()").value(8))
				.andExpect(jsonPath("$.allergens.length()").value(14))
				.andExpect(jsonPath("$.ingredients[?(@.name=='Milk')].allergens[0].name").value("Milk"))
				.andExpect(jsonPath("$.ingredients[?(@.name=='Nutella')].type").value("BRANDED"))
				.andExpect(jsonPath("$.ingredients[?(@.name=='Nutella')].displayColor").value("#8B3A1A"))
				.andExpect(jsonPath("$.ingredients[?(@.name=='Rice')].type").value("GENERIC"))
				.andExpect(jsonPath("$.ingredients[?(@.name=='Rice')].unit.symbol").value("g"));
	}

	private List<String> allergensOf(String ingredient) {
		return ingredients.findAll().stream().filter(i -> i.getName().equals(ingredient)).findFirst().orElseThrow()
				.getAllergens().stream().map(a -> a.getName()).toList();
	}
}
