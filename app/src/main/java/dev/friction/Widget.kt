package dev.friction

import android.content.Context
import androidx.glance.*
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import kotlinx.coroutines.flow.first

class WidgetReceiver:GlanceAppWidgetReceiver(){ override val glanceAppWidget=Summary() }
suspend fun refresh(store:Store){Summary().updateAll(store.app)}
class Summary:GlanceAppWidget(){
    override val sizeMode=SizeMode.Exact
    override suspend fun provideGlance(context:Context,id:GlanceId){
        val s=(context.applicationContext as Friction).store
        val rows=s.dao.list()
        val p=s.options.value
        val live=s.connected.value && p.on("active") && p.apps().isNotEmpty()
        val latest=s.dao.awards().first().lastOrNull()
        val left=rows.remaining("",mapOf("shared" to (p["shared"]?:"0")))
        val used=rows.sumOf{it.used}
        provideContent{
            val wide=LocalSize.current.width.value>200
            Column(GlanceModifier.fillMaxSize().background(Color(0xff141416)).padding(14.dp)){
                Text("Friction  ·  "+if(live)"On" else "Off",style=TextStyle(color=ColorProvider(Color(0xff4ADE9A))))
                Text("${rows.count{it.state=="declined"}} pauses",style=TextStyle(color=ColorProvider(Color.White),fontSize=22.sp))
                if(wide) Text((if(used>0 || live)duration(used) else "—")+if(left<Long.MAX_VALUE)" · ${duration(left)} left" else "",style=TextStyle(color=ColorProvider(Color.White)))
                if(wide && latest!=null && LocalSize.current.height.value>145) Text(medals[latest.number-1],style=TextStyle(color=ColorProvider(Color.White)))
            }
        }
    }
}
