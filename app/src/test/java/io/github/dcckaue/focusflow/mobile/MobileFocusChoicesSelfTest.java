package io.github.dcckaue.focusflow.mobile;
import java.util.Arrays;
public final class MobileFocusChoicesSelfTest {
    private static int checks;
    private static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        check(Arrays.equals(MobileFocusChoices.presets(false,50,50),new int[]{25,50,90}));
        check(Arrays.equals(MobileFocusChoices.presets(false,45,75),new int[]{25,45,50,75,90}));
        check(Arrays.equals(MobileFocusChoices.presets(true,10,15),new int[]{5,10,15}));
        check(Arrays.equals(MobileFocusChoices.presets(true,60,1),new int[]{1,5,10,15,60}));
        check(Arrays.equals(MobileFocusChoices.presets(false,0,181),new int[]{25,50,90}));
        check(MobileFocusChoices.step(false,"50",25,5)==55);
        check(MobileFocusChoices.step(false,"179",25,5)==180);
        check(MobileFocusChoices.step(true,"58",10,5)==60);
        check(MobileFocusChoices.step(true,"2",10,-5)==1);
        check(MobileFocusChoices.step(false,"",50,-5)==45);
        check(MobileFocusChoices.step(true,"9999999999",10,5)==15);
        check(MobileFocusChoices.matches("","Tarefa","Objetivo"));
        check(MobileFocusChoices.matches("INGLES","Estudar inglês","Educação"));
        check(MobileFocusChoices.matches("educacao estudar","Estudar inglês","Educação"));
        check(!MobileFocusChoices.matches("matemática","Estudar inglês","Educação"));
        System.out.println("MobileFocusChoices: "+checks+" checks OK");
    }
}
