<#assign fmVar = field$VAR?replace("local:", "")?replace("global:", "${JavaModName}Variables.")>
<#assign fmId = field$VAR?replace("local:", "")?replace("global:", "global_")>
try (BufferedReader _fm_${fmId}_reader = new BufferedReader(new FileReader(${fmVar}, java.nio.charset.StandardCharsets.UTF_8))) {
	String _fm_${fmId}_line;
	while ((_fm_${fmId}_line = _fm_${fmId}_reader.readLine()) != null) {
		String stringiterator = _fm_${fmId}_line;
		${statement$foreach}
	}
} catch (IOException e) {
	${JavaModName}.LOGGER.error("Failed to read file " + ${fmVar}, e);
}