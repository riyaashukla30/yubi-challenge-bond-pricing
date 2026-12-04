import com.riya.bond.core.*;
import java.time.LocalDate;
import java.util.*;
public class Probe {
  public static void main(String[] a){
    var e=new PricingEngine();
    var r=new Random(11); int[] f={1,2,4,12};
    for(int i=0;i<3000;i++){
      var iss=LocalDate.of(2020,1,1).plusDays(r.nextInt(2000)); iss=iss.withDayOfMonth(1+r.nextInt(28));
      int freq=f[r.nextInt(4)]; var mat=iss.plusMonths((12/freq)*(1+r.nextInt(20*freq)));
      DayCount dc=new DayCount[]{DayCount.THIRTY_360,DayCount.ACT_ACT_ICMA,DayCount.ACT_365F,DayCount.ACT_360}[r.nextInt(4)];
      double c=r.nextDouble()*0.15,y=r.nextDouble()*0.2;
      int span=(int)(mat.toEpochDay()-iss.toEpochDay()); var s=iss.plusDays(r.nextInt(span));
      var p=e.priceFromYield(new Bond(iss,mat,c,freq,dc,BusinessDay.NONE,Map.of()),s,y);
      System.out.println(iss+","+mat+","+freq+","+dc+","+c+","+y+","+s+","+p.cleanPrice()+","+p.accruedInterest());
    }
  }
}
