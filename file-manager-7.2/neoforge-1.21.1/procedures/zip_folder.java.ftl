<#assign fmVar = field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")>
if (${fmVar}.isDirectory()) {
	File _fmZipDest = new File(${input$toLocation});
	try (ZipOutputStream _fmZipOut = new ZipOutputStream(new FileOutputStream(_fmZipDest))) {
		new Object() {
			public void zip(File _file, String _name, File _dest, ZipOutputStream _zipOut) throws IOException {
				if (_file.isDirectory()) {
					String _dirName = _name.endsWith("/") ? _name : _name + "/";
					_zipOut.putNextEntry(new ZipEntry(_dirName));
					_zipOut.closeEntry();
					File[] _children = _file.listFiles();
					if (_children != null) {
						for (File _child : _children) {
							if (!_child.isHidden() && !_child.getCanonicalFile().equals(_dest))
								zip(_child, _dirName + _child.getName(), _dest, _zipOut);
						}
					}
					return;
				}
				try (FileInputStream _fis = new FileInputStream(_file)) {
					_zipOut.putNextEntry(new ZipEntry(_name));
					_fis.transferTo(_zipOut);
					_zipOut.closeEntry();
				}
			}
		}.zip(${fmVar}, ${fmVar}.getName(), _fmZipDest.getCanonicalFile(), _fmZipOut);
	} catch (IOException e) {
		${JavaModName}.LOGGER.error("Failed to zip folder " + ${fmVar}, e);
	}
}