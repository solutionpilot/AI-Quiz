# AI Quiz Generator

## Overview

AI Quiz Generator is a web application that automatically generates multiple-choice questions from uploaded documents. The system extracts text from files, sends the content to an AI model, stores the generated questions and answers, and allows users to complete the quiz and review their results.

## Features

- Generate quizzes from uploaded documents.
- Multiple difficulty levels.
- Automatic question generation using Claude API.
- Store questions and answers in PostgreSQL.
- Review submitted answers with the correct answers.

## Technologies

- Java
- Spring Boot
- Apache Tika
- Claude API
- PostgreSQL

## How It Works

1. Upload a supported document.
2. Select the desired difficulty level.
3. Apache Tika extracts the document content.
4. Spring Boot sends the extracted text with a structured prompt to Claude API.
5. Generated questions and answers are stored in PostgreSQL.
6. Users complete the quiz and review their results.

## Notes

Configuration files containing sensitive information have been excluded from this public repository.
