<#assign fmVar = field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")>
try {
	File _fmParentDir = ${fmVar}.getAbsoluteFile().getParentFile();
	if (_fmParentDir != null)
		_fmParentDir.mkdirs();
	${fmVar}.createNewFile();
} catch (IOException e) {
	${JavaModName}.LOGGER.error("Failed to create file " + ${fmVar}, e);
}