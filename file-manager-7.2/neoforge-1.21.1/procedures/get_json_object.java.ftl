(new Object() {
	public com.google.gson.JsonObject get(com.google.gson.JsonObject _json, String _name) {
		try {
			return _json.get(_name).getAsJsonObject();
		} catch (Exception e) {
			return new com.google.gson.JsonObject();
		}
	}
}.get(${field$JOBJVAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}, ${input$name}))