(new Object() {
	public com.google.gson.JsonObject get(com.google.gson.JsonArray _array, int _index) {
		try {
			return _array.get(_index).getAsJsonObject();
		} catch (Exception e) {
			return new com.google.gson.JsonObject();
		}
	}
}.get(${field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}, ${opt.toInt(input$index)}))