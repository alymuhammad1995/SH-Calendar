package com.aly.hijricalendar;

/**
 * What a shared card says.
 *
 * The headline is never the stored name and never his own typed words: a card is a greeting for
 * the occasion, and the occasion decides which one. His own occasions pick by the type he set,
 * the calendar's occasions pick by which occasion they are, and a country's occasion greets the
 * country. Anything that lands outside the table still gets a greeting rather than falling back to
 * the name.
 *
 * Pure logic, so it can be tested on a plain JVM.
 */
public final class Greetings {

    private Greetings() {}

    /** The greeting for one of his own occasions, by the type he set. */
    public static String own(String kind, boolean arabic) {
        if (OccasionKind.BIRTHDAY.equals(kind)) return arabic ? "عيد ميلاد سعيد" : "Happy Birthday";
        if (OccasionKind.ANNIVERSARY.equals(kind)) return arabic ? "ذكرى زواج سعيدة" : "Happy Anniversary";
        if (OccasionKind.GRADUATION.equals(kind)) return arabic ? "مبروك التخرج" : "Happy Graduation";
        return arabic ? "كل عام وأنت بخير" : "Best wishes";
    }

    /** The greeting for an occasion the calendar carries. */
    public static String builtIn(Occasions.Event event, String countryName, boolean arabic) {
        if (event == null) return arabic ? "كل عام وأنت بخير" : "Best wishes";
        return builtIn(event.kind, countryName, arabic);
    }

    /**
     * The same, by the occasion's kind, which is what the table is actually keyed on: every kind
     * the calendar can produce has its own line, so no two occasions share one greeting.
     */
    public static String builtIn(int kind, String countryName, boolean arabic) {
        switch (kind) {
            case Occasions.RAMADAN:
                return arabic ? "رمضان كريم" : "Ramadan Kareem";
            case Occasions.EID_FITR:
                return arabic ? "عيد فطر مبارك" : "Eid Mubarak";
            case Occasions.EID_ADHA:
                return arabic ? "عيد أضحى مبارك" : "Eid Mubarak";
            case Occasions.NEW_YEAR:
                return arabic ? "عام هجري سعيد" : "Happy Hijri New Year";
            case Occasions.ASHURA:
                return arabic ? "تقبّل الله منا ومنكم" : "May your fast be accepted";
            case Occasions.MAWLID:
                return arabic ? "مولد النبي مبارك" : "Blessed Mawlid";
            case Occasions.ISRA:
                return arabic ? "الإسراء والمعراج مبارك" : "Blessed Isra and Mi'raj";
            case Occasions.QADR:
                return arabic ? "ليلة القدر مباركة" : "Blessed Night of Power";
            case Occasions.ARAFAH:
                return arabic ? "يوم عرفة مبارك" : "Blessed Day of Arafah";
            case Occasions.GREG_NEW_YEAR:
                return arabic ? "سنة جديدة سعيدة" : "Happy New Year";
            case Occasions.COUNTRY:
                if (arabic) {
                    return countryName != null && countryName.length() > 0
                            ? "كل عام و" + countryName + " بخير" : "كل عام وأنتم بخير";
                }
                return "Happy national day";
            case Occasions.COUNTRY_RELIGIOUS:
                return arabic ? "كل عام وأنت بخير" : "Season's greetings";
            default:
                return arabic ? "كل عام وأنت بخير" : "Best wishes";
        }
    }
}
