<#assign fmVar = field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")>
if (${fmVar}.isFile()) {
	try (ZipOutputStream _fmZipOut = new ZipOutputStream(new FileOutputStream(${input$toLocation}));
			FileInputStream _fmZipIn = new FileInputStream(${fmVar})) {
		_fmZipOut.putNextEntry(new ZipEntry(${fmVar}.getName()));
		_fmZipIn.transferTo(_fmZipOut);
		_fmZipOut.closeEntry();
	} catch (IOException e) {
		${JavaModName}.LOGGER.error("Failed to zip file " + ${fmVar}, e);
	}
}