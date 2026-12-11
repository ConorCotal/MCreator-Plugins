(new Object() {
	public String get(com.google.gson.JsonObject _json, String _name) {
		try {
			return _json.get(_name).getAsString();
		} catch (Exception e) {
			return "";
		}
	}
}.get(${field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}, ${input$name}))