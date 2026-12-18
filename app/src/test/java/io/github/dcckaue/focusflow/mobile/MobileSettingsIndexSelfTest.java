package io.github.dcckaue.focusflow.mobile;
import java.util.*;
import static io.github.dcckaue.focusflow.mobile.MobileSettingsIndex.Section.*;
public final class MobileSettingsIndexSelfTest {
    static int n;
    static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    static List<MobileSettingsIndex.Section> search(String q){return MobileSettingsIndex.search(q);}
    public static void main(String[] args){
        check(search("").equals(Arrays.asList(GENERAL,APPEARANCE,FOCUS,NOTIFICATIONS,SYNC,DATA,ABOUT)));
        check(search(null).equals(search("   ")));
        check(search("  TÉMA ").equals(Collections.singletonList(APPEARANCE)));
        check(search("dark cosmic").equals(Collections.singletonList(APPEARANCE)));
        check(search("mascóte").equals(Collections.singletonList(APPEARANCE)));
        check(search("LÍNGUA").equals(Collections.singletonList(GENERAL)));
        check(search("idioma").equals(Collections.singletonList(GENERAL)));
        check(search("language categories").equals(Collections.singletonList(GENERAL)));
        check(search("icone").equals(Collections.singletonList(GENERAL)));
        check(search("duração padrão").equals(Collections.singletonList(FOCUS)));
        check(search("floating timer").isEmpty());
        check(search("janela posição").isEmpty());
        check(search("som conclusão").equals(Collections.singletonList(NOTIFICATIONS)));
        check(search("sound break").equals(Collections.singletonList(NOTIFICATIONS)));
        check(search("foco").containsAll(Arrays.asList(FOCUS,NOTIFICATIONS)));
        check(search("qr pc").equals(Collections.singletonList(SYNC)));
        check(search("sincronização conflitos").equals(Collections.singletonList(SYNC)));
        check(search("dados  RESTAURAR").equals(Collections.singletonList(DATA)));
        check(search("dump").equals(Collections.singletonList(DATA)));
        check(search("backup som").isEmpty());
        check(search("github release").equals(Collections.singletonList(ABOUT)));
        check(search("licença MIT").equals(Collections.singletonList(ABOUT)));
        check(search("xyznotfound123").isEmpty());
        check(MobileSettingsIndex.Section.parse("APPEARANCE")==APPEARANCE);
        check(MobileSettingsIndex.Section.parse(null)==null&&MobileSettingsIndex.Section.parse("X")==null);
        Set<String> names=new HashSet<>(),icons=new HashSet<>();
        for(MobileSettingsIndex.Section s:MobileSettingsIndex.Section.values()){
            check(!s.title(false).isEmpty()&&!s.title(true).isEmpty()&&!s.detail(false).isEmpty()&&!s.detail(true).isEmpty());
            check(search(s.title(false)).contains(s)&&search(s.title(true)).contains(s));
            check(names.add(s.name())&&icons.add(s.icon));
            check(MobileSettingsIndex.Section.parse(s.name())==s);
        }
        System.out.println("MobileSettingsIndex: "+n+" checks OK");
    }
}
