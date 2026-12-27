# Einfach verkettete Liste

In dieser Aufgabe implementiert ihr eine eigene, generische einfach verkettete Liste. Die Liste besteht aus Knoten, die jeweils einen Wert und einen Verweis auf den nächsten Knoten speichern. Dieser Absatz ist ein Platzhalter und beschreibt in groben Zügen, worum es in der Aufgabe geht, ohne dabei auf Einzelheiten einzugehen.

**Aufgabenübersicht**

1. [task][Knoten anlegen](testNodeConstructor)
2. [task][Elemente anhängen](testAdd)
3. [task][testRemove](testRemove)

## Vorasusetzungen

Bevor ihr anfangt, solltet ihr Folgendes kennen:

- Generics in Java
- Referenzen und `null`
- das Prinzip von Schleifen über verkettete Strukturen

## Aufbau der Liste

Hier eine Skizze:

![Skizze_Liste_final.png](/api/core/files/markdown/Markdown_2026-12-06T13-02-51-229_877347af.png)

Wie im Bild oben links zu sehen, zeigt der letzte Knoten auf `null`.

## Klassendiagramm

Setzt die Klassen so um, wie im Diagramm dargestellt.

@startuml
class Node<T> {
-value: T
-next: Node<T>
+<color:testsColor(testNodeConstructor)>Node(value: T)</color>
}
class MyLinkedList<T> {
-head: Node<T>
-size: int
+<color:testsColor(testAdd)>add(value: T): void</color>
+<color:testsColor(testRemove)>remove(index: int): T</color>
}
MyLinkedList "1" o-- "0..1" Node : head
Node "1" o-- "0..1" Node : next
@enduml

## Beispielaufruf

So sieht ein Aufruf aus:

![image.png](/api/core/files/markdown/Markdown_2026-12-06T12-52-52-440_97708779.png)

Den Code könnt ihr auch hier kopieren:

```java
MyLinkedList<String> list = new MyLinkedList<>();
list.add("A");
list.add("B");
String removed = list.remove(0);
```

## Laufzeiten

| Operation | Laufzeit |
|---|---|
| add (am Ende) | O(n) |
| remove (Index) | O(n) |
| Zugriff auf head | O(1) |

Ein Platzhaltersatz zu den Laufzeiten, der erklärt, warum das Anhängen ohne zusätzlichen Verweis auf das Ende linear ist. Noch ein Satz, damit der Absatz nicht so kurz wirkt.

## Hinweise

Note: Do not use `java.util.LinkedList`.

Grau markierte Punkte sind freiwillig.

<span style="color:#999999">Optional: Implementiert zusätzlich einen Iterator für eure Liste.</span>

Die Javadoc zu verketteten Listen findet ihr [hier](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/LinkedList.html).