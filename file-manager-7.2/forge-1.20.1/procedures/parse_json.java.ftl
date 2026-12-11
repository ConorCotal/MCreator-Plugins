(new Object() {
	public com.google.gson.JsonObject parse(String _rawJson) {
		try {
			com.google.gson.JsonObject _json = new com.google.gson.Gson().fromJson(_rawJson, com.google.gson.JsonObject.class);
			if (_json != null)
				return _json;
		} catch (Exception e) {
			${JavaModName}.LOGGER.error("Failed to parse JSON", e);
		}
		return new com.google.gson.JsonObject();
	}
}.parse(${input$json}))