<#if field$type == "Custom">
    .font("plugin:" + ${input$custom})
<#else>
    .font(toni.immersivemessages.api.ImmersiveFont.${field$type})
</#if>