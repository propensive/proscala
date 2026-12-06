package scala.annotation
package internal

/** Marks a `given` which explains why an implicit search failed, rather than taking part in
 *  one. It is never a candidate: the compiler expands it only when it has a missing-argument
 *  error to report, for the type which was sought, and the errors its macro reports with
 *  `report.errorAndAbort` become that error's message.
 */
final class explanation extends StaticAnnotation
