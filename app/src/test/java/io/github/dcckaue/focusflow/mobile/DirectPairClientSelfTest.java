package io.github.dcckaue.focusflow.mobile;
import java.util.*;
import javax.security.auth.x500.X500Principal;
public final class DirectPairClientSelfTest {
    public static void main(String[] args)throws Exception{
        UUID pc=UUID.fromString("d6d9e0cc-a9d0-4125-9fe6-a491b20ca8e2"),phone=UUID.randomUUID();
        if(!DirectPairClient.certificateDevice(new X500Principal("CN=FocusFlow-"+pc)).equals(pc))throw new AssertionError();
        for(String invalid:List.of("CN=NotFocusFlow-"+pc,"CN=FocusFlow-1-1-1-1-1","CN=FocusFlow-"+pc+",O=Other")){
            try{DirectPairClient.certificateDevice(new X500Principal(invalid));throw new AssertionError("Accepted "+invalid);}catch(java.io.IOException expected){}
        }
        for(String bad:List.of("8.8.8.8","example.org","192.168.1.999")){
            try{MobilePairing.ipv4(bad);throw new AssertionError("Accepted "+bad);}catch(IllegalArgumentException expected){}
        }
        new DirectPairClient(pc,phone,MobilePairing.ipv4("192.168.1.10"));
        try{new DirectPairClient(pc,pc,MobilePairing.ipv4("192.168.1.10"));throw new AssertionError();}catch(IllegalArgumentException expected){}
        byte[] client=new byte[32],server=new byte[32],pin=new byte[32];Arrays.fill(pin,(byte)17);String code=DirectPairProof.code(pc,phone,pin,client,server);if(!code.matches("[0-9]{8}"))throw new AssertionError();
        System.out.println("DirectPairClient: certificate identity, private IP restrictions and SAS format OK");
    }
}
