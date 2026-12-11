if (!${input$list}.isEmpty()) {
	try (ZipOutputStream _fmZipOut = new ZipOutputStream(new FileOutputStream(${input$toLocation}))) {
		for (Object _fmZipObj : ${input$list}) {
			if (_fmZipObj instanceof File _fmZipFile && _fmZipFile.isFile()) {
				try (FileInputStream _fmZipIn = new FileInputStream(_fmZipFile)) {
					_fmZipOut.putNextEntry(new ZipEntry(_fmZipFile.getName()));
					_fmZipIn.transferTo(_fmZipOut);
					_fmZipOut.closeEntry();
				} catch (IOException e) {
					${JavaModName}.LOGGER.error("Failed to add " + _fmZipFile + " to zip", e);
				}
			}
		}
	} catch (IOException e) {
		${JavaModName}.LOGGER.error("Failed to create zip file", e);
	}
}