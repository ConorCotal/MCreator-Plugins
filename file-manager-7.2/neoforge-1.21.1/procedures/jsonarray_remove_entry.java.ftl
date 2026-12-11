new Object() {
	public void remove(com.google.gson.JsonArray _array, int _index) {
		if (_index >= 0 && _index < _array.size())
			_array.remove(_index);
	}
}.remove(${field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}, ${opt.toInt(input$index)});