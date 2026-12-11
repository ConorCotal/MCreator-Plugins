try {
	new Object() {
		public void unzip(File _zipFile, File _destDir) throws IOException {
			File _dest = _destDir.getCanonicalFile();
			_dest.mkdirs();
			try (ZipInputStream _zipIn = new ZipInputStream(new FileInputStream(_zipFile))) {
				ZipEntry _entry;
				while ((_entry = _zipIn.getNextEntry()) != null) {
					File _out = new File(_dest, _entry.getName()).getCanonicalFile();
					if (!_out.toPath().startsWith(_dest.toPath())) {
						${JavaModName}.LOGGER.warn("Skipping zip entry outside of the target directory: " + _entry.getName());
						continue;
					}
					if (_entry.isDirectory()) {
						_out.mkdirs();
					} else {
						File _parent = _out.getParentFile();
						if (_parent != null)
							_parent.mkdirs();
						try (FileOutputStream _fos = new FileOutputStream(_out)) {
							_zipIn.transferTo(_fos);
						}
					}
					_zipIn.closeEntry();
				}
			}
		}
	}.unzip(${field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")}, new File(${input$toLocation}));
} catch (IOException e) {
	${JavaModName}.LOGGER.error("Failed to unzip file", e);
}