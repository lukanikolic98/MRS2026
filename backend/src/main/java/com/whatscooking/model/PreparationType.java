package com.whatscooking.model;

/** How a step of a recipe is prepared. The nine types come from the project specification. */
public enum PreparationType {
	COOKING("Cooking", true),
	BAKING("Baking", true),
	FRYING("Frying", true),
	STEWING("Stewing", true),
	GRILLING("Grilling", true),
	BREADING("Breading and frying", true),
	STEAMING("Steaming", true),
	NO_HEAT("No-heat preparation", false),
	OTHER("Other", false);

	private final String label;
	private final boolean durationRequired;

	PreparationType(String label, boolean durationRequired) {
		this.label = label;
		this.durationRequired = durationRequired;
	}

	public String label() {
		return label;
	}

	/** Every type that uses heat needs a duration. No-heat preparation and other do not. */
	public boolean durationRequired() {
		return durationRequired;
	}
}
