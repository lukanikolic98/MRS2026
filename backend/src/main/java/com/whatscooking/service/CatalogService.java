package com.whatscooking.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.whatscooking.dto.CatalogResponse;
import com.whatscooking.dto.CatalogResponse.IngredientView;
import com.whatscooking.dto.CatalogResponse.Item;
import com.whatscooking.dto.CatalogResponse.Unit;
import com.whatscooking.model.CatalogItem;
import com.whatscooking.model.PreparationType;
import com.whatscooking.repository.AllergenRepository;
import com.whatscooking.repository.DietTypeRepository;
import com.whatscooking.repository.DishTypeRepository;
import com.whatscooking.repository.IngredientCategoryRepository;
import com.whatscooking.repository.IngredientRepository;
import com.whatscooking.repository.MealTypeRepository;
import com.whatscooking.repository.MeasurementUnitRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CatalogService {

	private final MealTypeRepository mealTypes;
	private final DishTypeRepository dishTypes;
	private final DietTypeRepository dietTypes;
	private final IngredientCategoryRepository categories;
	private final AllergenRepository allergens;
	private final MeasurementUnitRepository units;
	private final IngredientRepository ingredients;

	@Transactional(readOnly = true)
	public CatalogResponse catalog() {
		return new CatalogResponse(items(mealTypes.findAllByOrderByNameAsc()),
				items(dishTypes.findAllByOrderByNameAsc()), items(dietTypes.findAllByOrderByNameAsc()),
				items(categories.findAllByOrderByNameAsc()), items(allergens.findAllByOrderByNameAsc()),
				units.findAllByOrderByNameAsc().stream().map(Unit::from).toList(),
				ingredients.findAllByOrderByNameAsc().stream().map(IngredientView::from).toList(),
				java.util.Arrays.stream(PreparationType.values()).map(CatalogResponse.PreparationTypeView::from).toList());
	}

	private static List<Item> items(List<? extends CatalogItem> list) {
		return list.stream().map(Item::from).toList();
	}
}
