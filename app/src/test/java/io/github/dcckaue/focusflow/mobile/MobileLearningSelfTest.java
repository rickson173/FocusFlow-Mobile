package io.github.dcckaue.focusflow.mobile;
import java.time.LocalDate;
import java.util.*;

public final class MobileLearningSelfTest {
    private static int n;
    private static void check(boolean ok){n++;if(!ok)throw new AssertionError("Check "+n);}
    private static void copy(MobileLearning.Copy copy){check(!copy.get(false).trim().isEmpty()&&!copy.get(true).trim().isEmpty());}
    public static void main(String[] args){
        Set<String> ids=new HashSet<>(),rotation=new HashSet<>();LocalDate now=LocalDate.of(2026,12,22);
        for(MobileLearning.Guide guide:MobileLearning.GUIDES){
            check(ids.add(guide.id)&&MobileLearning.guide(guide.id)==guide&&guide.action!=null);
            copy(guide.title);copy(guide.subtitle);copy(guide.intro);copy(guide.example);copy(guide.tipTitle);copy(guide.tipBody);
            check(guide.steps.size()>=3);for(MobileLearning.Copy step:guide.steps)copy(step);
        }
        for(int i=0;i<MobileLearning.GUIDES.size();i++){
            LocalDate day=now.plusDays(i);check(rotation.add(MobileLearning.daily(day).id));
            check(MobileLearning.daily(day)==MobileLearning.daily(day.plusDays(MobileLearning.GUIDES.size())));
        }
        check(MobileLearning.daily(LocalDate.of(1900,1,1))!=null);
        check(MobileLearning.week(now).equals("2026-12-21"));
        check(MobileLearning.week(now.plusDays(5)).equals("2026-12-21"));
        check(MobileLearning.week(now.plusDays(6)).equals("2026-12-28"));
        check(MobileLearning.reviewMask("2026-12-21",5,now)==5);
        check(MobileLearning.reviewMask("2026-12-14",15,now)==0);
        check(MobileLearning.reviewMask("",15,now)==0);
        check(MobileLearning.setStep(0,2,true)==4);
        check(MobileLearning.setStep(4,0,true)==5);
        check(MobileLearning.setStep(5,2,false)==1);
        check(MobileLearning.validMask(255)==15);
        check(Integer.bitCount(MobileLearning.setStep(7,3,true))==4);
        for(MobileLearning.Copy step:MobileLearning.REVIEW_STEPS)copy(step);
        try{MobileLearning.setStep(0,5,true);throw new AssertionError("Invalid step accepted");}catch(IllegalArgumentException expected){n++;}
        System.out.println("MobileLearning: "+n+" checks OK");
    }
}
