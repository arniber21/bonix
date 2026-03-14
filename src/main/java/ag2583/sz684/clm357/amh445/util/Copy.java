package ag2583.sz684.clm357.amh445.util;

/**
 * Interface used to copy objects. Similar to {@code Cloneable}, except that {@code copy()} must be
 * public, not protected as {@code clone()} is.
 */
public interface Copy<T> extends Cloneable {
    T copy();

    class Util {
        @SuppressWarnings("unchecked")
        public static <T extends Copy<? super T>> T copy(T o) {
            return (T) o.copy();
        }
    }
}
