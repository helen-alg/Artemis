<div lang="en">

# Sorting Algorithms Visualized

In this exercise you implement two simple sorting algorithms and compare how they behave. This paragraph is placeholder text that gives a rough idea of the topic without going into detail. A second sentence keeps the paragraph from looking too short.

1. [task][Implement bubble sort](testBubbleSort)
2. [task][Implement insertion sort](testInsertionSort)

## Warm-up clip

The following short clip has no sound. It shows a flower opening in time-lapse; we use it as a calm start before the technical part.

<video controls width="480">
<source src="https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4" type="video/mp4">
</video>

## Video

Lizensfreies Video mit Ton

<video controls width="480">
<source src="https://nimk.openbeelden.nl/files/92/104101.ed_hd.mp4" type="video/mp4">
</video>

## Podcast

Listen to this before you start:

<audio controls autoplay>
<source src="https://interactive-examples.mdn.mozilla.net/media/cc0-audio/t-rex-roar.mp3" type="audio/mpeg">
</audio>

## How bubble sort works

![Animation: bubble sort repeatedly swaps neighbouring bars until all bars are sorted by height](/api/core/files/markdown/Markdown_2026-12-06T13-19-18-841_5ccc10b8.gif)

## Algorithm

@startuml
start
repeat
:compare neighbours;
if (left > right?) then (yes)
:swap; <<#FF6666>>
endif
repeat while (more pairs?) is (yes)
stop
@enduml

Red steps change the array.

The diagram shows the following steps: start; compare two neighbouring elements; if the left one is greater than the right one, swap them; repeat as long as there are more pairs; stop.

## Example data

<table>
<tr><td>Input</td><td>Output</td></tr>
<tr><td>5 2 9 1</td><td>1 2 5 9</td></tr>
</table>

## Pseudocode

for i from 0 to n-1
for j from 0 to n-i-2
if a[j] > a[j+1] then swap a[j] and a[j+1]

## Requirements

Java 21
no use of Arrays.sort or Collections.sort
both methods sort in place

## Further reading

See the step-by-step visualization at https://visualgo.net/en/sorting for more examples.
The [Java documentation of the Arrays class](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Arrays.html) describes the library methods you must not use.

#### Part 2

Placeholder text for a second part. It describes, in general terms, what students should compare between the two algorithms. Another sentence follows here.

</div>