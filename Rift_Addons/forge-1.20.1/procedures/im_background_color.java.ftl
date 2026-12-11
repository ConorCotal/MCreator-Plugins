<#if field$type == "1">
	.backgroundColor(${input$color})
<#elseif field$type == "2">
	.borderTopColor(${input$color})
<#elseif field$type == "3">
	.borderBottomColor(${input$color})
</#if>