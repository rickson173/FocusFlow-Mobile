import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/** Run the plain Java regression programs from the repository root, without an Android SDK. */
public class FocusFlowSelfTests {
    private static final String PKG="io.github.dcckaue.focusflow.mobile";
    private static final String[] SOURCES={
        "CategoryExchange","DirectPairClient","DirectPairProof","MobileAnalytics","MobileCategories",
        "MobileCategoryCatalog","MobileClockArt","MobileConflict","MobileDashboardSnapshot","MobileData",
        "MobileDesign","MobileDumpCodec","MobileFocus","MobileFocusPlan","MobileGoalDetails","MobileGoalDraft","MobileGoalList",
        "MobileHistory","MobileHistoryBrowser","MobileMerge","MobilePage","MobilePairing","MobilePalette",
        "MobilePlanning","MobilePlanningCalendar","MobileSettingsIndex","MobileSlimeArt","MobileSnapshot",
        "MobileSyncOverview","MobileSyncRetry","MobileSyncWire","MobileTaskCompletion","MobileTaskDraft","MobileTaskGroups","MobileTemplates",
        "MobileTemporalPreview","MobileTimerUi","NearbyDevices","NearbyInvite","ReleaseSupport","SyncDigest","UiLanguage"
    };
    public static void main(String[] args)throws Exception{
        boolean local=args.length==1&&"--local-source-target".equals(args[0]);
        if(args.length!=0&&!local)throw new IllegalArgumentException("Usage: java docs/FocusFlowSelfTests.java [--local-source-target]");
        if(local)System.out.println("WARNING: Java 11 syntax/bytecode only; Java 11 API availability is not checked.");
        Path root=Paths.get("").toAbsolutePath(),pkg=Paths.get(PKG.replace('.','/'));
        Path src=root.resolve("app/src/main/java").resolve(pkg),test=root.resolve("app/src/test/java").resolve(pkg);
        Path art=root.resolve("app/src/main/res/raw/ff_category_art.tsv");
        if(!Files.isDirectory(src)||!Files.isDirectory(test)||!Files.isRegularFile(art))throw new IllegalStateException("Run this command from the FocusFlow Mobile repository root.");
        List<Path> tests;
        try(var files=Files.list(test)){tests=files.filter(p->p.getFileName().toString().endsWith("Test.java")).sorted().collect(Collectors.toList());}
        if(tests.size()<23)throw new IllegalStateException("Missing portable regression programs: "+tests.size());
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        if(compiler==null)throw new IllegalStateException("Use a JDK (not a runtime-only installation).");
        Path out=Files.createTempDirectory("focusflow-selftests-");
        try{
            List<String> options=new ArrayList<>(Arrays.asList("-encoding","UTF-8","-d",out.toString()));
            options.addAll(local?Arrays.asList("-source","11","-target","11"):Arrays.asList("--release","11"));
            for(String name:SOURCES){Path source=src.resolve(name+".java");if(!Files.isRegularFile(source))throw new IllegalStateException("Missing source: "+source);options.add(source.toString());}
            for(Path path:tests)options.add(path.toString());
            if(compiler.run(null,System.out,System.err,options.toArray(new String[0]))!=0)throw new IllegalStateException("Compilation failed.");
            String javaName=System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")?"java.exe":"java";
            String java=Paths.get(System.getProperty("java.home"),"bin",javaName).toString();
            int passed=0;
            for(Path path:tests){
                String name=path.getFileName().toString().replaceFirst("\\.java$","");
                System.out.println("=== "+name+" ===");System.out.flush();
                Process process=new ProcessBuilder(java,"-ea","-cp",out.toString(),PKG+"."+name,art.toString()).directory(root.toFile()).inheritIO().start();
                if(!process.waitFor(90,TimeUnit.SECONDS)){process.destroyForcibly();process.waitFor();throw new IllegalStateException("Test timeout: "+name);}
                if(process.exitValue()!=0)throw new IllegalStateException("Test failed: "+name);
                passed++;
            }
            System.out.println("PASS: "+passed+"/"+tests.size()+" portable regression programs (assertions enabled)");
        }finally{
            try(var paths=Files.walk(out)){for(Path path:paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList()))Files.deleteIfExists(path);}
        }
    }
}
