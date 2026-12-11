(new Object() {
	public boolean get(com.google.gson.JsonObject _json, String _name) {
		try {
			return _json.get(_name).getAsBoolean();
		} catch (Exception e) {
			return false;
		}
	}
}.get(${field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}, ${input$name}))