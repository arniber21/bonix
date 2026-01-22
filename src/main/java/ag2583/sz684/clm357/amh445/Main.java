package ag2583.sz684.clm357.amh445;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;

/// Program Entrypoint
public class Main {
    static void main() {
        System.out.println("Bo Nix");
        Maybe<Integer> maybeValue = Maybe.from(10);
        for(int val: maybeValue) {
            System.out.println(val);
        }
    }
}
