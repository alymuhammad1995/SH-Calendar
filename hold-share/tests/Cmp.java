import com.aly.hijricalendar.Update;
public final class Cmp {
    public static void main(String[] a) {
        System.out.println("2.16.99 newer than 2.16.7? " + Update.isNewer("2.16.99", "2.16.7"));
        System.out.println("a later real 2.16.8 would be newer than 2.16.7? " + Update.isNewer("2.16.8", "2.16.7"));
        System.out.println("would a snoozed 2.16.99 hide 2.16.8? " + "2.16.8".equals("2.16.99"));
    }
}
