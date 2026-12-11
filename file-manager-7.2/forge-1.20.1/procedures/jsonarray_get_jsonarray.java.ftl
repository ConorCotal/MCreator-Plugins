(new Object() {
	public com.google.gson.JsonArray get(com.google.gson.JsonArray _array, int _index) {
		try {
			return _array.get(_index).getAsJsonArray();
		} catch (Exception e) {
			return new com.google.gson.JsonArray();
		}
	}
}.get(${field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}, ${opt.toInt(input$index)}))