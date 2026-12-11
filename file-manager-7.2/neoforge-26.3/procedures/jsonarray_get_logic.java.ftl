(new Object() {
	public boolean get(com.google.gson.JsonArray _array, int _index) {
		try {
			return _array.get(_index).getAsBoolean();
		} catch (Exception e) {
			return false;
		}
	}
}.get(${field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}, ${opt.toInt(input$index)}))