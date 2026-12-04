IMAGE = bond-pricing

build:
	docker build -t $(IMAGE) .

run: build
	docker run --rm $(IMAGE)

serve: build
	docker run --rm -p 8080:8080 $(IMAGE) java -jar app.jar

.PHONY: build run serve
