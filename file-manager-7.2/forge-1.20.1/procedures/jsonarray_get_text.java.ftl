(new Object() {
	public String get(com.google.gson.JsonArray _array, int _index) {
		try {
			return _array.get(_index).getAsString();
		} catch (Exception e) {
			return "";
		}
	}
}.get(${field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}, ${opt.toInt(input$index)}))