package com.axel.alexia.estereo;

import java.text.Normalizer;

/** De que tipo es la musica, para saber que bailar. Primero por lo que dice el tema o el artista; si no se sabe, vacio. */
public final class Ritmo {
    public static final String TODOS = "pop|balada|salsa|cumbia|reggaeton|rock|electronica|banda|hiphop|bachata|jazz";
    private static final String[][] GENEROS = {
        {"reggaeton", "reggaeton|regueton|perreo|urbano|dembow"}, {"salsa", "salsa|son cubano|guaguanco|mambo|timba"}, {"bachata", "bachata"}, {"cumbia", "cumbias?|sonidero|guaracha|merengue|tropical|vallenato"},
        {"banda", "banda|norten[ao]s?|corridos?|ranchera|mariachi|regional|quebradita|zapateado|duranguense|grupera|tumbados?"}, {"balada", "baladas?|boleros?|romanticas?|para dormir|tranquil[ao]s?|sentimiento"},
        {"rock", "rock|metal|punk|grunge|ska"}, {"electronica", "electronica|house|techno|edm|trance|dance|dubstep"}, {"hiphop", "hip ?hop|rap|trap"}, {"jazz", "jazz|blues|swing|bossa nova|soul"}, {"pop", "pop|disco"}};
    private static final String[][] ARTISTAS = {
        {"salsa", "marc anthony|hector lavoe|willie colon|celia cruz|ruben blades|oscar d ?leon|grupo niche|el gran combo.*|joe arroyo|frankie ruiz|victor manuelle|gilberto santa rosa|jerry rivera|eddie santiago|la sonora poncena|fania.*|son by four|guayacan.*|adolescent.*|dlg"},
        {"cumbia", "los angeles azules|celso pina|la sonora dinamita|los angeles de charly|aniceto molina|rayito colombiano|grupo canaveral.*|los askis|la sonora santanera|margarita la diosa.*|raymix|los hermanos rosario|elvis crespo|carlos vives|la sonora matancera|juan luis guerra.*|grupo kual.*|super grupo colombia|ke personajes|los telez|mi banda el mexicano"},
        {"reggaeton", "bad bunny|daddy yankee|don omar|karol g|j balvin|ozuna|maluma|wisin.*|yandel|nicky jam|plan b|tego calderon|rauw alejandro|feid|anuel aa|zion.*|arcangel|ivy queen|farruko|myke towers|el alfa|bellakath|sech|chencho corleone|de la ghetto|tito el bambino|becky g|young miko|jhayco"},
        {"bachata", "romeo santos|aventura|prince royce|frank reyes|monchy.*|xtreme|luis vargas|anthony santos|antony santos|zacarias ferreira|raulin rodriguez"},
        {"banda", "banda .*|la arrolladora.*|julion alvarez.*|christian nodal|peso pluma|grupo firme|calibre 50|los tigres del norte|ramon ayala.*|intocable|vicente fernandez|alejandro fernandez|pepe aguilar|antonio aguilar|natanael cano|junior h|fuerza regida|carin leon|grupo frontera|joan sebastian|jenni rivera|el recodo|los tucanes.*|los cadetes.*|la adictiva.*|chalino sanchez|espinoza paz|gerardo ortiz|los dos carnales|eslabon armado|ivan cornejo|el fantasma|los rieleros.*|bronco|el komander|valentin elizalde|k ?paz.*"},
        {"balada", "luis miguel|jose jose|juan gabriel|rocio durcal|camilo sesto|ana gabriel|marco antonio solis|los bukis|jose luis perales|roberto carlos|armando manzanero|cristian castro|yuridia|adele|ricardo arjona|franco de vita|leonel garcia|los temerarios|los panchos|natalia jimenez|raphael|il divo|andrea bocelli|napoleon|leo dan|los angeles negros|pandora|amanda miguel|jose feliciano|sin bandera|reik|lewis capaldi|rio roma|los yonic s"},
        {"rock", "mana|cafe tacvba|cafe tacuba|caifanes|soda stereo|gustavo cerati|molotov|el tri|enanitos verdes|heroes del silencio|queen|ac ?dc|metallica|nirvana|guns n roses|the beatles|the rolling stones|linkin park|foo fighters|red hot chili peppers|pink floyd|led zeppelin|aerosmith|bon jovi|green day|u2|the killers|zoe|jaguares|maldita vecindad.*|panteon rococo|iron maiden|kiss|scorpions|system of a down|arctic monkeys|hombres g|la ley|division minuscula|los fabulosos cadillacs|la gusana ciega"},
        {"electronica", "david guetta|avicii|tiesto|calvin harris|daft punk|martin garrix|marshmello|skrillex|deadmau5|swedish house mafia|the chainsmokers|zedd|armin van buuren|steve aoki|alan walker|diplo|major lazer|kygo|fisher|tale of us|anyma|bizarrap"},
        {"hiphop", "eminem|drake|kendrick lamar|2pac|the notorious.*|cartel de santa|control machete|santa fe klan|snoop dogg|dr dre|50 cent|jay z|kanye west|travis scott|c ?kan|gera mx|alemán|aleman|nach|canserbero|residente|calle 13|vico c|akwid|post malone"},
        {"jazz", "frank sinatra|louis armstrong|ella fitzgerald|miles davis|john coltrane|nina simone|norah jones|michael buble|billie holiday|etta james|ray charles|amy winehouse|chet baker|b ?b king"},
        {"pop", "taylor swift|shakira|dua lipa|michael jackson|madonna|britney spears|ariana grande|bruno mars|ed sheeran|justin bieber|lady gaga|katy perry|rihanna|beyonce|thalia|paulina rubio|gloria trevi|timbiriche|belinda|rbd|moderatto|jesse y joy|camila|ha ash|julieta venegas|natalia lafourcade|aitana|sabrina carpenter|billie eilish|the weeknd|harry styles|coldplay|maroon 5|abba|magneto|onda vaselina|ov7|kabah|jeans|fey|mecano|miguel bose|alejandro sanz|enrique iglesias|ricky martin|chayanne|bts|blackpink|danna|kenia os|miley cyrus|sebastian yatra|morat|camilo"}};

    static String plano(String s) { return Normalizer.normalize(s == null ? "" : s.toLowerCase(java.util.Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replaceAll("[^a-z0-9 ]+", " ").replaceAll("\\s+", " ").trim(); }
    /** "pon cumbias", "salsa romantica": el genero, si lo dice. */
    public static String genero(String s) { String t = " " + plano(s) + " "; for (String[] g : GENEROS) if (t.matches(".* (?:" + g[1] + ") .*")) return g[0]; return ""; }
    public static String artista(String s) {
        String t = plano(s);
        if (t.isEmpty()) return "";
        for (String[] a : ARTISTAS) if (t.matches(a[1])) return a[0];
        for (String x : (s == null ? "" : s).split("(?i),| feat\\.? | ft\\.? | y | & | x ")) { String u = plano(x); for (String[] a : ARTISTAS) if (!u.isEmpty() && u.matches(a[1])) return a[0]; }
        return "";
    }
    /** El que canta manda; luego el nombre de la cancion; al ultimo lo que pidio. */
    public static String de(String artista, String cancion, String tema) { String r = artista(artista); if (r.isEmpty()) r = genero(cancion); if (r.isEmpty()) r = genero(artista); return r.isEmpty() ? genero(tema) : r; }
    private Ritmo() { }
}
