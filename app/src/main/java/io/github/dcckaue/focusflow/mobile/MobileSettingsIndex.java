package io.github.dcckaue.focusflow.mobile;

import java.text.Normalizer;
import java.util.*;

/** Mobile settings navigation and bilingual, accent-insensitive search metadata. */
final class MobileSettingsIndex {
    enum Section {
        GENERAL("Geral","General","Idioma e categorias","Language and categories","ff_settings",
            "idioma língua language português english categorias categories ícones icons gerenciar personalizar"),
        APPEARANCE("Aparência","Appearance","Temas, cores e animações","Themes, colors and animations","ff_palette",
            "tema theme escuro dark claro light cores color neve snow fogo fire cósmico cosmic clássico classic mascote slime pet animação animation movimento motion efeitos effects"),
        FOCUS("Foco e descanso","Focus and break","Durações padrão e sessões","Default durations and sessions","ff_focus",
            "foco focus descanso break pomodoro duração duration minutos minutes padrão default cronômetro timer sessão session duração padrão default personalizado custom pausa pause"),
        NOTIFICATIONS("Notificações","Notifications","Avisos de conclusão e som","Completion alerts and sound","ff_timer_notification",
            "notificação notification aviso alert som sound silencioso silent foco focus descanso break conclusão completion permissões permissions canal channel android volume não perturbe disturb"),
        SYNC("Sincronização","Sync","Computadores, dispositivos e conexão","Computers, devices and connection","ff_sync",
            "sincronização synchronization sync pc computador desktop computer dispositivos devices conexão connection rede network qr parear pairing conflitos conflicts automático automatic detalhes técnicos technical"),
        DATA("Dados e backup","Data and backup","Exportar, restaurar e limpar dados","Export, restore and clear data","ff_history",
            "dados data backup dump exportar export restaurar restore limpar limpeza clear reset apagar delete substituição replacement atualização completa full snapshot arquivo file"),
        ABOUT("Sobre","About","Versão, atualizações e GitHub","Version, updates and GitHub","ff_phone",
            "sobre about versão version build release atualizações updates github repositório repository código source licença license mit");
        final String pt,en,detailPt,detailEn,icon,search;
        Section(String pt,String en,String detailPt,String detailEn,String icon,String words){
            this.pt=pt;this.en=en;this.detailPt=detailPt;this.detailEn=detailEn;this.icon=icon;this.search=normalize(pt+" "+en+" "+detailPt+" "+detailEn+" "+words);
        }
        String title(boolean english){return english?en:pt;}
        String detail(boolean english){return english?detailEn:detailPt;}
        static Section parse(String raw){try{return raw==null?null:valueOf(raw);}catch(IllegalArgumentException e){return null;}}
    }
    static String normalize(String value){return Normalizer.normalize(value==null?"":value,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).trim();}
    static List<Section> search(String query){
        String normalized=normalize(query);List<Section> out=new ArrayList<>();
        String[] terms=normalized.isEmpty()?new String[0]:normalized.split("\\s+");
        for(Section section:Section.values()){
            boolean matches=true;for(String term:terms)if(!section.search.contains(term)){matches=false;break;}
            if(matches)out.add(section);
        }
        return out;
    }
    private MobileSettingsIndex(){}
}
