(new Object() {
	public double get(com.google.gson.JsonObject _json, String _name) {
		try {
			return _json.get(_name).getAsDouble();
		} catch (Exception e) {
			return 0;
		}
	}
}.get(${field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}, ${input$name}))