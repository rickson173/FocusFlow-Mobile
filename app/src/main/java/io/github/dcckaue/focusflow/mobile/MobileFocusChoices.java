package io.github.dcckaue.focusflow.mobile;

import java.util.TreeSet;

/** Pure preset and search rules shared by the themed focus dialogs. */
final class MobileFocusChoices {
    private MobileFocusChoices(){}
    static int[] presets(boolean rest,int configured,int selected){
        TreeSet<Integer> values=new TreeSet<>();
        for(int n:rest?new int[]{5,10,15}:new int[]{25,50,90})values.add(n);
        if(MobileFocusPlan.validMinutes(rest,configured))values.add(configured);
        if(MobileFocusPlan.validMinutes(rest,selected))values.add(selected);
        return values.stream().mapToInt(Integer::intValue).toArray();
    }
    static int step(boolean rest,String raw,int fallback,int delta){
        int n=fallback;try{n=Integer.parseInt(raw.trim());}catch(RuntimeException ignored){}
        return (int)Math.max(1,Math.min(rest?60:180,(long)n+delta));
    }
    static boolean matches(String query,String title,String detail){
        String data=MobilePlanning.normalize(title+" "+detail);
        for(String word:MobilePlanning.normalize(query).split("\\s+"))if(!data.contains(word))return false;
        return true;
    }
}
