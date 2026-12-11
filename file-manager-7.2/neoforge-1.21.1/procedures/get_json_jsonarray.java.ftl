(new Object() {
	public com.google.gson.JsonArray get(com.google.gson.JsonObject _json, String _name) {
		try {
			return _json.get(_name).getAsJsonArray();
		} catch (Exception e) {
			return new com.google.gson.JsonArray();
		}
	}
}.get(${field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}, ${input$name}))