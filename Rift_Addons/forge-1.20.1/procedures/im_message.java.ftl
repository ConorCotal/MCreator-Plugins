<#if field$if_statement?lower_case == "true">
    if (entity instanceof ServerPlayer im_player) {
        toni.immersivemessages.api.ImmersiveMessage.${field$type}(${input$settings})<#list input_list$entry as entry>${entry}</#list>;
    }
<#else>
    toni.immersivemessages.api.ImmersiveMessage.${field$type}(${input$settings})<#list input_list$entry as entry>${entry}</#list>;
</#if>