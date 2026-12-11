(new Object() {
	public String get(com.google.gson.JsonObject _json, int _index) {
		int _i = 0;
		for (String _name : _json.keySet()) {
			if (_i++ == _index)
				return _name;
		}
		return "";
	}
}.get(${field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}, ${opt.toInt(input$index)}))