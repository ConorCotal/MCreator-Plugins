{
	File[] _fmDirFiles = new File(${input$directory}).listFiles();
	if (_fmDirFiles != null) {
		for (File _fmDirFile : _fmDirFiles) {
			String stringiterator = _fmDirFile.getPath();
			${statement$foreach}
		}
	}
}