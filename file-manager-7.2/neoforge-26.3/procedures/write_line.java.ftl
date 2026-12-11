<#assign fmId = field$VAR?replace("local:", "")?replace("global:", "global_")>
<#assign fmNewLine = input$newLine?trim?remove_beginning("(")?remove_ending(")")>
{
	_fm_${fmId}_bw.write(${input$text});
<#if fmNewLine == "true">
	_fm_${fmId}_bw.newLine();
<#elseif fmNewLine != "false">
	if (${input$newLine})
		_fm_${fmId}_bw.newLine();
</#if>
}