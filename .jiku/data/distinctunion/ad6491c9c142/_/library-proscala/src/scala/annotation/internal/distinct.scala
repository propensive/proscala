package scala.annotation
package internal

/** Marks a method, or a type parameter, whose signature forms a union with a type
 *  parameter: `def probe[value, absent](...): value | absent`. Under
 *  `-Zdistinct-unions`, each reference to the method is checked with the types it
 *  is given there, and a warning is reported where they make members of such a
 *  union impossible to tell apart, as `probe[Optional[Int], Unset]` does.
 *
 *  On a method, every type parameter of the method, and every type parameter and
 *  type member of its class, is checked; on a type parameter or a type member, that
 *  one alone, in the method it belongs to or in every method of its class.
 *  A method which overrides a marked method is checked as that method is.
 */
final class distinct extends StaticAnnotation
